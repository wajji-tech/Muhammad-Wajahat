package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CoachListing
import com.example.data.model.UserRole
import com.example.ui.FormeviaFitnessData
import com.example.ui.components.formatUsd
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

internal fun formatProfileTimestamp(timestamp: Timestamp?): String {
  if (timestamp == null) return "Recently"
  return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(timestamp.toDate())
}

@Composable
internal fun ProfileSubscriptionCard(
  data: FormeviaFitnessData,
  onNavigateToCoaching: () -> Unit,
  onNavigateToWorkouts: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val myCompletedPurchases =
    remember(data.purchases, data.profile.userId) {
      data.purchases.filter { it.userId == data.profile.userId && it.status == "completed" }
    }
  val totalInvestedCents =
    remember(myCompletedPurchases) { myCompletedPurchases.sumOf { it.amountCents } }
  val appLicensePrice = formatUsd(data.storeSettings.downloadPriceCents)
  val coachTierPrice = formatUsd(data.storeSettings.coachUpgradePriceCents)

  Card(
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().testTag("profile_subscription_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.WorkspacePremium,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Subscription & Tier Status",
            style = MaterialTheme.typography.titleLarge,
          )
        }
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Text(
            text =
              when (data.effectiveRole) {
                UserRole.ADMIN -> "OWNER ADMIN"
                UserRole.COACH -> "COACH ACTIVE"
                UserRole.CLIENT -> "CLIENT TIER"
              },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      SubscriptionStatusRow(
        label = "App Store / Play License",
        value = "Active • $appLicensePrice",
        badgeText = "PAID",
        isHighlighted = true,
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

      when (data.effectiveRole) {
        UserRole.COACH -> {
          SubscriptionStatusRow(
            label = "Coach Account Tier",
            value =
              if (data.profile.coachFeePaid) "Unlocked ($coachTierPrice)"
              else "Active (Admin Approved)",
            badgeText = "VERIFIED",
            isHighlighted = true,
          )
        }

        UserRole.ADMIN -> {
          SubscriptionStatusRow(
            label = "Platform Control Tier",
            value = "Full Owner Admin Privileges",
            badgeText = "ADMIN",
            isHighlighted = true,
          )
        }

        UserRole.CLIENT -> {
          SubscriptionStatusRow(
            label = "Coach Account Tier",
            value = "Not unlocked • $coachTierPrice one-time fee",
            badgeText = "CLIENT",
            isHighlighted = false,
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

      SubscriptionStatusRow(
        label = "Workout Packs Owned",
        value =
          "${data.unlockedPackIds.size} of ${data.workoutPacks.size} packs • ${formatUsd(totalInvestedCents)} spent",
        badgeText = if (data.unlockedPackIds.isNotEmpty()) "UNLOCKED" else "STORE",
        isHighlighted = data.unlockedPackIds.isNotEmpty(),
      )

      if (data.effectiveRole == UserRole.CLIENT) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = onNavigateToCoaching,
            shape = CircleShape,
            modifier = Modifier.weight(1f).height(48.dp).testTag("profile_upgrade_coach_btn"),
          ) {
            Text(
              text = "Unlock Coach • $coachTierPrice",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          OutlinedButton(
            onClick = onNavigateToWorkouts,
            shape = CircleShape,
            modifier = Modifier.height(48.dp).testTag("profile_browse_packs_btn"),
          ) {
            Text("Packs")
          }
        }
      }
    }
  }
}

@Composable
private fun SubscriptionStatusRow(
  label: String,
  value: String,
  badgeText: String,
  isHighlighted: Boolean,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
      )
    }
    Spacer(modifier = Modifier.width(8.dp))
    Surface(
      shape = CircleShape,
      color =
        if (isHighlighted) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceVariant,
    ) {
      Text(
        text = badgeText,
        style = MaterialTheme.typography.labelSmall,
        color =
          if (isHighlighted) MaterialTheme.colorScheme.onSecondaryContainer
          else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      )
    }
  }
}

@Composable
internal fun ProfileRoleSpecificCard(
  data: FormeviaFitnessData,
  onSaveCoachListing: (String, String) -> Unit,
  onNavigateToCoaching: () -> Unit,
  onNavigateToWorkouts: () -> Unit,
  onNavigateToAdmin: () -> Unit,
  modifier: Modifier = Modifier,
) {
  when (data.effectiveRole) {
    UserRole.COACH -> {
      val myListing =
        remember(data.coaches, data.profile.userId) {
          data.coaches.firstOrNull { it.coachId == data.profile.userId }
        }
      CoachRoleProfileCard(
        data = data,
        listing = myListing,
        onSaveCoachListing = onSaveCoachListing,
        onOpenCoachDashboard = onNavigateToCoaching,
        modifier = modifier,
      )
    }

    UserRole.CLIENT -> {
      ClientRoleProfileCard(
        data = data,
        onOpenCoachingHub = onNavigateToCoaching,
        onOpenWorkoutStore = onNavigateToWorkouts,
        modifier = modifier,
      )
    }

    UserRole.ADMIN -> {
      AdminRoleProfileCard(
        data = data,
        onOpenAdminConsole = onNavigateToAdmin,
        modifier = modifier,
      )
    }
  }
}

@Composable
private fun CoachRoleProfileCard(
  data: FormeviaFitnessData,
  listing: CoachListing?,
  onSaveCoachListing: (String, String) -> Unit,
  onOpenCoachDashboard: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val activePlans = remember(data.coachingPlans) { data.coachingPlans.count { it.status == "active" } }
  var isEditingListing by rememberSaveable { mutableStateOf(false) }
  var specialty by rememberSaveable(listing?.specialty) {
    mutableStateOf(listing?.specialty ?: "Strength & Conditioning")
  }
  var bio by rememberSaveable(listing?.bio) {
    mutableStateOf(listing?.bio ?: "Helping Formevia athletes train smarter.")
  }

  Card(
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().testTag("profile_role_info_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.Groups,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = "Coach Workspace Details", style = MaterialTheme.typography.titleLarge)
        }
        TextButton(
          onClick = { isEditingListing = !isEditingListing },
          modifier = Modifier.testTag("edit_coach_listing_btn"),
        ) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(if (isEditingListing) "Close" else "Edit Bio")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ProfileMetricTile(
          label = "Clients",
          value = data.assignedClients.size.toString(),
          modifier = Modifier.weight(1f),
        )
        ProfileMetricTile(
          label = "Active Plans",
          value = activePlans.toString(),
          modifier = Modifier.weight(1f),
        )
        ProfileMetricTile(
          label = "Directory",
          value = if (listing?.active == true) "Live" else "Ready",
          modifier = Modifier.weight(1f),
        )
      }

      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "SPECIALTY",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
          )
          Text(
            text = listing?.specialty?.ifBlank { "Strength & Conditioning" }
              ?: "Strength & Conditioning",
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            text = listing?.bio?.ifBlank { "Add a short coaching bio so clients can discover your methodology." }
              ?: "Complete your public bio so clients can select you in the Coach Directory.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      AnimatedVisibility(
        visible = isEditingListing,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = specialty,
            onValueChange = { specialty = it },
            label = { Text("Coaching Specialty") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("coach_specialty_input"),
          )
          OutlinedTextField(
            value = bio,
            onValueChange = { bio = it },
            label = { Text("Coach Bio") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("coach_bio_input"),
          )
          Button(
            onClick = {
              onSaveCoachListing(specialty, bio)
              isEditingListing = false
            },
            enabled = specialty.isNotBlank(),
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_coach_listing_btn"),
          ) {
            Text("Save Coach Directory Profile")
          }
        }
      }

      FilledTonalButton(
        onClick = onOpenCoachDashboard,
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_open_coaching_btn"),
      ) {
        Text("Open Coach Dashboard")
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun ClientRoleProfileCard(
  data: FormeviaFitnessData,
  onOpenCoachingHub: () -> Unit,
  onOpenWorkoutStore: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val totalMinutes = remember(data.workoutLogs) { data.workoutLogs.sumOf { it.durationMinutes } }
  val activePlans = remember(data.coachingPlans) { data.coachingPlans.count { it.status == "active" } }
  val assignedCoach =
    remember(data.coaches, data.profile.assignedCoachId) {
      data.coaches.firstOrNull { it.coachId == data.profile.assignedCoachId }
    }
  val unlockedPacks =
    remember(data.workoutPacks, data.unlockedPackIds) {
      data.workoutPacks.filter { data.unlockedPackIds.contains(it.id) }
    }

  Card(
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().testTag("profile_role_info_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.FitnessCenter,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = "Athlete & Coaching Summary", style = MaterialTheme.typography.titleLarge)
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ProfileMetricTile(
          label = "Workouts",
          value = data.workoutLogs.size.toString(),
          modifier = Modifier.weight(1f),
        )
        ProfileMetricTile(
          label = "Minutes",
          value = totalMinutes.toString(),
          modifier = Modifier.weight(1f),
        )
        ProfileMetricTile(
          label = "Active Plans",
          value = activePlans.toString(),
          modifier = Modifier.weight(1f),
        )
      }

      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "ASSIGNED COACH",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = data.profile.assignedCoachName.ifBlank { "No coach selected yet" },
              style = MaterialTheme.typography.titleMedium,
            )
            if (assignedCoach != null) {
              Text(
                text = assignedCoach.specialty,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              Text(
                text = "Pick a coach to receive personalized weekly training plans.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          if (data.profile.assignedCoachId.isNotBlank()) {
            Icon(
              imageVector = Icons.Filled.Verified,
              contentDescription = "Assigned coach active",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "UNLOCKED WORKOUT PACKS",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (unlockedPacks.isEmpty()) {
          Text(
            text = "No in-app workout packs unlocked yet. Visit the Store to unlock structured programs.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
          ) {
            items(unlockedPacks, key = { it.id }) { pack ->
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Filled.LockOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(14.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = pack.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
              }
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilledTonalButton(
          onClick = onOpenCoachingHub,
          shape = CircleShape,
          modifier = Modifier.weight(1f).height(48.dp).testTag("profile_open_coaching_btn"),
        ) {
          Text(if (data.profile.assignedCoachId.isBlank()) "Find a Coach" else "Coaching Plans")
        }
        OutlinedButton(
          onClick = onOpenWorkoutStore,
          shape = CircleShape,
          modifier = Modifier.weight(1f).height(48.dp).testTag("profile_open_store_btn"),
        ) {
          Icon(
            imageVector = Icons.Filled.Storefront,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Store")
        }
      }
    }
  }
}

@Composable
private fun AdminRoleProfileCard(
  data: FormeviaFitnessData,
  onOpenAdminConsole: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val totalRevenueCents =
    remember(data.purchases) {
      data.purchases.filter { it.status == "completed" }.sumOf { it.amountCents }
    }
  val publishedPacks = remember(data.workoutPacks) { data.workoutPacks.count { it.published } }

  Card(
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().testTag("profile_role_info_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.AdminPanelSettings,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = "Owner Admin Platform Summary", style = MaterialTheme.typography.titleLarge)
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ProfileMetricTile(
          label = "Users",
          value = data.allUsers.size.toString(),
          modifier = Modifier.weight(1f),
        )
        ProfileMetricTile(
          label = "Coaches",
          value = data.coaches.size.toString(),
          modifier = Modifier.weight(1f),
        )
        ProfileMetricTile(
          label = "Packs Live",
          value = "$publishedPacks/${data.workoutPacks.size}",
          modifier = Modifier.weight(1f),
        )
      }

      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "TOTAL IN-APP & COACH REVENUE",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
              text = formatUsd(totalRevenueCents),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
          Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }

      FilledTonalButton(
        onClick = onOpenAdminConsole,
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_open_admin_btn"),
      ) {
        Text("Open Admin Control Center")
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
internal fun ProfileMetricTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
