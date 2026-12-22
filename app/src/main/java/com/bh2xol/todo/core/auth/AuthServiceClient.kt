package com.bh2xol.todo.core.auth

import android.content.Context
import android.os.Build
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PublicKeyCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

sealed interface AuthResult<out T> {
    data class Success<T>(val data: T) : AuthResult<T>
    data class Error(val message: String) : AuthResult<Nothing>
}

/**
 * Optional client for BH2XOL/auth-service (OTP + System Passkey).
 * When authBaseUrl is blank, the app runs completely offline in local-first mode.
 */
object AuthServiceClient {

    suspend fun requestOtp(baseUrl: String, email: String, password: String): AuthResult<Unit> =
        withContext(Dispatchers.IO) {
            val clean = baseUrl.trim().trimEnd('/')
            val body = JSONObject().put("email", email.trim()).put("password", password).toString()
            val (code, json) = request("POST", "$clean/login", body)
            if (code in 200..299 && json.optBoolean("ok")) AuthResult.Success(Unit)
            else AuthResult.Error(json.optString("error").ifBlank { "请求失败 ($code)" })
        }

    suspend fun verifyOtp(baseUrl: String, otp: String): AuthResult<String> =
        withContext(Dispatchers.IO) {
            val clean = baseUrl.trim().trimEnd('/')
            val body = JSONObject().put("code", otp.trim()).toString()
            val (code, json) = request("POST", "$clean/verify", body)
            val token = json.optString("token")
            if (code in 200..299 && json.optBoolean("ok") && token.isNotBlank()) AuthResult.Success(token)
            else AuthResult.Error(json.optString("error").ifBlank { "验证失败 ($code)" })
        }

    suspend fun verifyToken(baseUrl: String, token: String): Boolean =
        withContext(Dispatchers.IO) {
            val clean = baseUrl.trim().trimEnd('/')
            if (clean.isBlank() || token.isBlank()) return@withContext false
            val encoded = URLEncoder.encode(token, "UTF-8")
            val (code, json) = request("GET", "$clean/verify-token?token=$encoded")
            code in 200..299 && json.optBoolean("ok")
        }

    suspend fun logout(baseUrl: String, token: String) {
        withContext(Dispatchers.IO) {
            val clean = baseUrl.trim().trimEnd('/')
            if (clean.isNotBlank() && token.isNotBlank()) {
                request("POST", "$clean/logout", "{}", bearerToken = token)
            }
        }
    }

    suspend fun loginWithPasskey(context: Context, baseUrl: String): AuthResult<String> {
        val clean = baseUrl.trim().trimEnd('/')
        val (optCode, optJson) = withContext(Dispatchers.IO) {
            request("POST", "$clean/webauthn/login/options", "{}")
        }
        val challengeId = optJson.optString("challengeId")
        if (optCode !in 200..299 || challengeId.isBlank()) {
            return AuthResult.Error(optJson.optString("error").ifBlank { "获取 Passkey 参数失败" })
        }
        val cleanOpt = JSONObject(optJson.toString()).apply { remove("challengeId") }.toString()
        return try {
            val cm = CredentialManager.create(context)
            val res = cm.getCredential(context, GetCredentialRequest(listOf(GetPublicKeyCredentialOption(cleanOpt))))
            val cred = res.credential as? PublicKeyCredential
                ?: return AuthResult.Error("未获取到 Passkey 凭证")
            val verifyBody = JSONObject()
                .put("challengeId", challengeId)
                .put("response", JSONObject(cred.authenticationResponseJson))
                .toString()
            val (vCode, vJson) = withContext(Dispatchers.IO) {
                request("POST", "$clean/webauthn/login/verify", verifyBody)
            }
            val token = vJson.optString("token")
            if (vCode in 200..299 && vJson.optBoolean("ok") && token.isNotBlank()) AuthResult.Success(token)
            else AuthResult.Error(vJson.optString("error").ifBlank { "Passkey 登录失败" })
        } catch (e: Exception) {
            AuthResult.Error(e.message ?: "已取消 Passkey 登录")
        }
    }

    suspend fun bindPasskey(context: Context, baseUrl: String, token: String): AuthResult<Unit> {
        val clean = baseUrl.trim().trimEnd('/')
        val (optCode, optJson) = withContext(Dispatchers.IO) {
            request("POST", "$clean/webauthn/register/options", "{}", bearerToken = token)
        }
        val challengeId = optJson.optString("challengeId")
        if (optCode !in 200..299 || challengeId.isBlank()) {
            return AuthResult.Error(optJson.optString("error").ifBlank { "获取 Passkey 注册参数失败" })
        }
        val cleanOpt = JSONObject(optJson.toString()).apply { remove("challengeId") }.toString()
        return try {
            val cm = CredentialManager.create(context)
            val res = cm.createCredential(context, CreatePublicKeyCredentialRequest(cleanOpt)) as CreatePublicKeyCredentialResponse
            val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
            val verifyBody = JSONObject()
                .put("challengeId", challengeId)
                .put("name", deviceName)
                .put("response", JSONObject(res.registrationResponseJson))
                .toString()
            val (vCode, vJson) = withContext(Dispatchers.IO) {
                request("POST", "$clean/webauthn/register/verify", verifyBody, bearerToken = token)
            }
            if (vCode in 200..299 && vJson.optBoolean("ok")) AuthResult.Success(Unit)
            else AuthResult.Error(vJson.optString("error").ifBlank { "Passkey 绑定失败" })
        } catch (e: Exception) {
            AuthResult.Error(e.message ?: "已取消绑定")
        }
    }

    private fun request(
        method: String,
        urlStr: String,
        body: String? = null,
        bearerToken: String? = null,
    ): Pair<Int, JSONObject> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "{}"
            val json = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
            code to json
        } catch (e: Exception) {
            -1 to JSONObject().put("error", e.message ?: "网络异常")
        } finally {
            conn?.disconnect()
        }
    }
}
