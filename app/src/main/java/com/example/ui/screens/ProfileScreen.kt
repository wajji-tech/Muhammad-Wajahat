package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ThemePreference
import com.example.data.model.UserRole
import com.example.notifications.FormeviaNotificationManager
import com.example.ui.FormeviaFitnessData
import com.example.ui.components.formatUsd

@Composable
fun ProfileScreen(
  data: FormeviaFitnessData,
  themePreference: ThemePreference,
  notificationsEnabled: Boolean,
  onSaveProfile: (String, String) -> Unit,
  onSaveCoachListing: (String, String) -> Unit,
  onSelectTheme: (ThemePreference) -> Unit,
  onToggleNotifications: (Boolean) -> Unit,
  onNavigateToCoaching: () -> Unit,
  onNavigateToWorkouts: () -> Unit,
  onNavigateToAdmin: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val notifPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      onToggleNotifications(granted)
    }
  var isEditingAccount by rememberSaveable { mutableStateOf(false) }
  var displayName by rememberSaveable(data.profile.displayName) {
    mutableStateOf(data.profile.displayName)
  }
  var fitnessGoal by rememberSaveable(data.profile.fitnessGoal) {
    mutableStateOf(data.profile.fitnessGoal)
  }

  val myPurchases =
    remember(data.purchases, data.profile.userId) {
      data.purchases.filter { it.userId == data.profile.userId }
    }

  val initials =
    remember(data.profile.displayName) {
      data.profile.displayName
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.take(1).uppercase() }
        .ifEmpty { "FV" }
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // 1. Account Details Hero Card
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
            ),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("profile_identity_card"),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .background(
                    Brush.linearGradient(
                      listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        MaterialTheme.colorScheme.surfaceContainerLowest,
                      )
                    )
                  )
                  .padding(18.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(60.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = initials,
                      style = MaterialTheme.typography.titleLarge,
                      color = MaterialTheme.colorScheme.onPrimary,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }

                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = data.profile.displayName.ifBlank { "Formevia Member" },
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = data.profile.email.ifBlank { "Signed in with Google" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Surface(
                      shape = CircleShape,
                      color = MaterialTheme.colorScheme.primaryContainer,
                      modifier = Modifier.testTag("profile_role_badge"),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Icon(
                          imageVector =
                            when (data.effectiveRole) {
                              UserRole.ADMIN -> Icons.Filled.AdminPanelSettings
                              UserRole.COACH -> Icons.Filled.Groups
                              UserRole.CLIENT -> Icons.Filled.FitnessCenter
                            },
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.onPrimaryContainer,
                          modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                          text = data.effectiveRole.label.uppercase(),
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                      }
                    }

                    Surface(
                      shape = CircleShape,
                      color = MaterialTheme.colorScheme.surface,
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                      Text(
                        text = "ID ${data.profile.userId.take(6).uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      )
                    }
                  }
                }
              }
            }

            Column(
              modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Account Details",
                  style = MaterialTheme.typography.titleMedium,
                )
                TextButton(
                  onClick = { isEditingAccount = !isEditingAccount },
                  modifier = Modifier.testTag("edit_profile_toggle_btn"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(if (isEditingAccount) "Cancel" else "Edit Profile")
                }
              }

              AccountDetailRow(
                icon = Icons.Filled.Flag,
                label = "Primary Fitness Goal",
                value = data.profile.fitnessGoal.ifBlank { "Build Lean Strength" },
              )
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
              AccountDetailRow(
                icon = Icons.Filled.CalendarMonth,
                label = "Member Since",
                value = formatProfileTimestamp(data.profile.createdAt),
              )
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
              AccountDetailRow(
                icon = Icons.Filled.VerifiedUser,
                label = "Authentication",
                value = "Google Sign-In • Verified",
              )

              AnimatedVisibility(
                visible = isEditingAccount,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
              ) {
                Column(
                  modifier = Modifier.padding(top = 6.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
                  )
                  OutlinedTextField(
                    value = fitnessGoal,
                    onValueChange = { fitnessGoal = it },
                    label = { Text("Primary Fitness Goal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_goal_input"),
                  )
                  Button(
                    onClick = {
                      onSaveProfile(displayName, fitnessGoal)
                      isEditingAccount = false
                    },
                    enabled = displayName.isNotBlank(),
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_profile_btn"),
                  ) {
                    Text("Save Account Details")
                  }
                }
              }
            }
          }
        }
      }

      // 2. Subscription & Tier Status
      item {
        ProfileSubscriptionCard(
          data = data,
          onNavigateToCoaching = onNavigateToCoaching,
          onNavigateToWorkouts = onNavigateToWorkouts,
        )
      }

      // 3. Role-Specific Information (Coach, Client, or Admin)
      item {
        ProfileRoleSpecificCard(
          data = data,
          onSaveCoachListing = onSaveCoachListing,
          onNavigateToCoaching = onNavigateToCoaching,
          onNavigateToWorkouts = onNavigateToWorkouts,
          onNavigateToAdmin = onNavigateToAdmin,
        )
      }

      // 4. Coaching Notifications Toggle
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.NotificationsActive,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(text = "Coaching Push Alerts", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Alert me for new workout plans, Coach messages & progress reports.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = notificationsEnabled,
              onCheckedChange = { checked ->
                if (
                  checked &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !FormeviaNotificationManager.hasNotificationPermission(context)
                ) {
                  notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                  onToggleNotifications(checked)
                }
              },
              modifier = Modifier.testTag("coaching_alerts_switch"),
            )
          }
        }
      }

      // 5. Appearance Settings
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(modifier = Modifier.padding(18.dp)) {
            Text(text = "Appearance", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(
              modifier = Modifier.fillMaxWidth().testTag("theme_selector_row")
            ) {
              ThemePreference.entries.forEachIndexed { idx, pref ->
                SegmentedButton(
                  selected = themePreference == pref,
                  onClick = { onSelectTheme(pref) },
                  shape =
                    SegmentedButtonDefaults.itemShape(
                      index = idx,
                      count = ThemePreference.entries.size,
                    ),
                ) {
                  Text(pref.label)
                }
              }
            }
          }
        }
      }

      // 5. Purchase Receipts
      item { Text(text = "Your Purchase Receipts", style = MaterialTheme.typography.headlineMedium) }

      if (myPurchases.isEmpty()) {
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = "Your in-app workout pack and Coach tier receipts will appear here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(myPurchases, key = { it.id }) { purchase ->
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                shape = CircleShape,
                color =
                  if (purchase.purchaseType == "coach_upgrade")
                    MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(38.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector =
                      if (purchase.purchaseType == "coach_upgrade")
                        Icons.Filled.WorkspacePremium
                      else Icons.Filled.FitnessCenter,
                    contentDescription = null,
                    tint =
                      if (purchase.purchaseType == "coach_upgrade")
                        MaterialTheme.colorScheme.onPrimaryContainer
                      else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }

              Column(modifier = Modifier.weight(1f)) {
                Text(text = purchase.itemTitle, style = MaterialTheme.typography.titleSmall)
                Text(
                  text =
                    "${purchase.purchaseType.replace("_", " ").uppercase()} • ${formatProfileTimestamp(purchase.createdAt)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = formatUsd(purchase.amountCents),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = purchase.status.uppercase(),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }

      // 6. Sign Out
      item {
        OutlinedButton(
          onClick = onSignOut,
          shape = CircleShape,
          colors =
            ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Logout,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Sign Out")
        }
      }
    }
  }
}

@Composable
private fun AccountDetailRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  value: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(18.dp),
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
      )
    }
  }
}
