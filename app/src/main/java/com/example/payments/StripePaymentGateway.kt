package com.example.payments

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.stripe.android.PaymentConfiguration
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

data class StripeConfigStatus(
  val publishableKeyConfigured: Boolean,
  val backendUrlConfigured: Boolean,
) {
  val isReadyForLiveCheckout: Boolean
    get() = publishableKeyConfigured && backendUrlConfigured
}

data class StripeCheckoutSession(
  val paymentIntentId: String,
  val paymentIntentClientSecret: String,
  val customerId: String?,
  val ephemeralKeySecret: String?,
  val publishableKey: String,
)

class StripePaymentGateway(
  private val auth: FirebaseAuth = Firebase.auth,
  private val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .build(),
) {

  fun getConfigStatus(): StripeConfigStatus {
    val pk = BuildConfig.STRIPE_PUBLISHABLE_KEY.trim()
    val backendUrl = BuildConfig.STRIPE_BACKEND_URL.trim()
    val pkReady =
      pk.isNotBlank() &&
        !pk.contains("PLACEHOLDER", ignoreCase = true) &&
        (pk.startsWith("pk_test_") || pk.startsWith("pk_live_"))
    val parsedUrl = backendUrl.toHttpUrlOrNull()
    val urlReady =
      parsedUrl != null &&
        parsedUrl.scheme.equals("https", ignoreCase = true) &&
        !backendUrl.contains("PLACEHOLDER", ignoreCase = true) &&
        !parsedUrl.host.equals("example.com", ignoreCase = true) &&
        !parsedUrl.host.endsWith(".example.com", ignoreCase = true)
    return StripeConfigStatus(
      publishableKeyConfigured = pkReady,
      backendUrlConfigured = urlReady,
    )
  }

  fun initializeIfConfigured(context: Context) {
    val status = getConfigStatus()
    if (status.publishableKeyConfigured) {
      PaymentConfiguration.init(context.applicationContext, BuildConfig.STRIPE_PUBLISHABLE_KEY.trim())
    }
  }

  suspend fun createPaymentIntent(
    context: Context,
    purchaseType: String,
    itemId: String,
    itemTitle: String,
    amountCents: Long,
    userEmail: String,
    displayName: String,
  ): Result<StripeCheckoutSession> {
    val config = getConfigStatus()
    if (!config.publishableKeyConfigured) {
      return Result.failure(
        IllegalStateException(
          "Stripe publishable key is not configured. Add STRIPE_PUBLISHABLE_KEY in AI Studio Secrets."
        )
      )
    }
    if (!config.backendUrlConfigured) {
      return Result.failure(
        IllegalStateException(
          "Stripe checkout backend URL is not configured. Set an HTTPS STRIPE_BACKEND_URL in AI Studio Secrets."
        )
      )
    }

    val currentUser =
      auth.currentUser
        ?: return Result.failure(IllegalStateException("Sign in with Google before checking out."))

    return try {
      val idToken = currentUser.getIdToken(false).await()?.token
      if (idToken.isNullOrBlank()) {
        return Result.failure(IllegalStateException("Unable to verify Firebase session token."))
      }

      val endpoint =
        BuildConfig.STRIPE_BACKEND_URL.trim().trimEnd('/') + "/create-payment-intent"
      val payload =
        JSONObject().apply {
          put("userId", currentUser.uid)
          put("email", userEmail.ifBlank { currentUser.email ?: "" })
          put("name", displayName)
          put("purchaseType", purchaseType)
          put("itemId", itemId)
          put("itemTitle", itemTitle)
          put("amountCents", amountCents)
          put("currency", "usd")
        }

      val requestBody = payload.toString().toRequestBody(JSON_MEDIA_TYPE)
      val request =
        Request.Builder()
          .url(endpoint)
          .addHeader("Authorization", "Bearer $idToken")
          .addHeader("Accept", "application/json")
          .post(requestBody)
          .build()

      val responseJson =
        withContext(Dispatchers.IO) {
          httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
              val serverMsg =
                runCatching { JSONObject(raw).optString("error").ifBlank { JSONObject(raw).optString("message") } }
                  .getOrNull()
                  ?.takeIf { it.isNotBlank() }
              throw IllegalStateException(
                serverMsg ?: "Checkout server returned HTTP ${response.code}"
              )
            }
            JSONObject(raw)
          }
        }

      val clientSecret =
        responseJson
          .optString("paymentIntentClientSecret")
          .ifBlank { responseJson.optString("paymentIntent") }
          .ifBlank { responseJson.optString("clientSecret") }
      if (clientSecret.isBlank() || !clientSecret.contains("_secret_")) {
        return Result.failure(
          IllegalStateException("Stripe backend response did not include a valid PaymentIntent client secret.")
        )
      }

      val resolvedPk =
        responseJson
          .optString("publishableKey")
          .takeIf { it.startsWith("pk_test_") || it.startsWith("pk_live_") }
          ?: BuildConfig.STRIPE_PUBLISHABLE_KEY.trim()

      PaymentConfiguration.init(context.applicationContext, resolvedPk)

      val customerId =
        responseJson
          .optString("customerId")
          .ifBlank { responseJson.optString("customer") }
          .ifBlank { null }
      val ephemeralKey =
        responseJson
          .optString("ephemeralKeySecret")
          .ifBlank { responseJson.optString("ephemeralKey") }
          .ifBlank { null }

      val paymentIntentId = clientSecret.substringBefore("_secret_").ifBlank { "pi_stripe" }

      Result.success(
        StripeCheckoutSession(
          paymentIntentId = paymentIntentId,
          paymentIntentClientSecret = clientSecret,
          customerId = customerId,
          ephemeralKeySecret = ephemeralKey,
          publishableKey = resolvedPk,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Stripe PaymentIntent initialization failed: ${e.message}")
      Result.failure(e)
    }
  }

  private companion object {
    const val TAG = "StripePaymentGateway"
    val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
  }
}
