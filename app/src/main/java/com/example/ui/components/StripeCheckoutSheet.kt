package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.WorkoutPack
import com.example.payments.StripeCheckoutSession
import com.example.payments.StripeConfigStatus
import com.stripe.android.paymentsheet.PaymentSheet
import com.stripe.android.paymentsheet.PaymentSheetResult
import kotlinx.coroutines.launch

sealed interface StripeCheckoutRequest {
  val itemTitle: String
  val itemSubtitle: String
  val amountCents: Long

  data class CoachUpgrade(
    val feeCents: Long,
    val specialty: String,
    val bio: String,
  ) : StripeCheckoutRequest {
    override val itemTitle: String = "Formevia Coach Account"
    override val itemSubtitle: String = "Coach Studio, client roster & custom plan builder"
    override val amountCents: Long = feeCents
  }

  data class WorkoutPackPurchase(val pack: WorkoutPack) : StripeCheckoutRequest {
    override val itemTitle: String = pack.title
    override val itemSubtitle: String =
      "${pack.category} • ${pack.durationWeeks} weeks • ${pack.exercises.size} exercises"
    override val amountCents: Long = pack.priceCents
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StripeCheckoutHost(
  request: StripeCheckoutRequest?,
  customerEmail: String,
  stripeConfigStatus: StripeConfigStatus,
  onPrepareCheckout: suspend (Context, StripeCheckoutRequest) -> Result<StripeCheckoutSession>,
  onPaymentCompleted: (StripeCheckoutRequest, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var isPreparing by remember { mutableStateOf(false) }
  var checkoutError by remember { mutableStateOf<String?>(null) }
  var pendingSession by remember { mutableStateOf<StripeCheckoutSession?>(null) }

  val latestRequest by rememberUpdatedState(request)
  val latestSession by rememberUpdatedState(pendingSession)
  val latestOnCompleted by rememberUpdatedState(onPaymentCompleted)
  val latestOnDismiss by rememberUpdatedState(onDismiss)

  // Must be created unconditionally in composition so the ActivityResultLauncher registers safely.
  val paymentSheet =
    PaymentSheet.Builder { result ->
      when (result) {
        is PaymentSheetResult.Completed -> {
          val activeReq = latestRequest
          val paymentIntentId = latestSession?.paymentIntentId ?: "pi_stripe_completed"
          checkoutError = null
          pendingSession = null
          if (activeReq != null) {
            latestOnCompleted(activeReq, paymentIntentId)
          }
          latestOnDismiss()
        }
        is PaymentSheetResult.Canceled -> {
          checkoutError = "Payment canceled. No charge was made."
        }
        is PaymentSheetResult.Failed -> {
          checkoutError =
            result.error.localizedMessage ?: "Payment failed. Please verify your card and retry."
        }
      }
    }.build()

  if (request != null) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = {
        if (!isPreparing) {
          checkoutError = null
          pendingSession = null
          onDismiss()
        }
      },
      sheetState = sheetState,
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
            .testTag("stripe_checkout_sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Icon(
                imageVector = Icons.Filled.CreditCard,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(8.dp).size(20.dp),
              )
            }
            Column {
              Text(text = "Stripe Checkout", style = MaterialTheme.typography.headlineSmall)
              Text(
                text = "Encrypted payment via Stripe PaymentSheet",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = "TLS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
        }

        // Order Summary Card
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainerLowest,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = request.itemTitle,
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text = request.itemSubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Total Due",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = formatUsd(request.amountCents),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            if (customerEmail.isNotBlank()) {
              Text(
                text = "Receipt & account sync: $customerEmail",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (!stripeConfigStatus.isReadyForLiveCheckout) {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
            modifier = Modifier.fillMaxWidth().testTag("stripe_config_notice"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.VerifiedUser,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onTertiaryContainer,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Stripe Environment Setup Required",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
              }
              ConfigStatusRow(
                label = "STRIPE_PUBLISHABLE_KEY",
                configured = stripeConfigStatus.publishableKeyConfigured,
              )
              ConfigStatusRow(
                label = "STRIPE_BACKEND_URL (HTTPS)",
                configured = stripeConfigStatus.backendUrlConfigured,
              )
              Text(
                text =
                  "Add your Stripe publishable key (pk_test_... or pk_live_...) and HTTPS checkout server URL in AI Studio Secrets to launch Stripe PaymentSheet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }
          }
        }

        checkoutError?.let { errorMsg ->
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth().testTag("stripe_error_banner"),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
              )
              Text(
                text = errorMsg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }

        Button(
          onClick = {
            if (isPreparing) return@Button
            checkoutError = null
            isPreparing = true
            scope.launch {
              val result = onPrepareCheckout(context, request)
              isPreparing = false
              val session = result.getOrNull()
              if (session != null) {
                pendingSession = session
                val builder =
                  PaymentSheet.Configuration.Builder("Formevia Fitness")
                    .allowsDelayedPaymentMethods(false)
                if (!session.customerId.isNullOrBlank() && !session.ephemeralKeySecret.isNullOrBlank()) {
                  builder.customer(
                    PaymentSheet.CustomerConfiguration(
                      id = session.customerId,
                      ephemeralKeySecret = session.ephemeralKeySecret,
                    )
                  )
                }
                if (customerEmail.isNotBlank()) {
                  builder.defaultBillingDetails(
                    PaymentSheet.BillingDetails(email = customerEmail)
                  )
                }
                paymentSheet.presentWithPaymentIntent(
                  paymentIntentClientSecret = session.paymentIntentClientSecret,
                  configuration = builder.build(),
                )
              } else {
                checkoutError =
                  result.exceptionOrNull()?.localizedMessage
                    ?: "Could not initialize Stripe checkout session."
              }
            }
          },
          enabled = !isPreparing && stripeConfigStatus.isReadyForLiveCheckout,
          shape = CircleShape,
          modifier =
            Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("stripe_pay_now_btn"),
        ) {
          if (isPreparing) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Preparing Stripe Checkout…")
          } else {
            Icon(
              imageVector = Icons.Filled.CreditCard,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Pay ${formatUsd(request.amountCents)} with Stripe")
          }
        }

        OutlinedButton(
          onClick = {
            if (!isPreparing) {
              checkoutError = null
              pendingSession = null
              onDismiss()
            }
          },
          enabled = !isPreparing,
          shape = CircleShape,
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
          Text("Cancel")
        }
      }
    }
  }
}

@Composable
private fun ConfigStatusRow(
  label: String,
  configured: Boolean,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Icon(
      imageVector = if (configured) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
      contentDescription = null,
      tint =
        if (configured) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onTertiaryContainer,
      modifier = Modifier.size(15.dp),
    )
    Text(
      text = "$label: ${if (configured) "Configured" else "Missing"}",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onTertiaryContainer,
    )
  }
}
