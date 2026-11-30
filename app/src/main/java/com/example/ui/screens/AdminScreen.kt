package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CoachListing
import com.example.data.model.PurchaseRecord
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.WorkoutPack
import com.example.ui.FormeviaFitnessData
import com.example.ui.components.SubscriptionsManagerTab
import com.example.ui.components.UsersManagerTab
import com.example.ui.components.WorkoutPackEditorDialog
import com.example.ui.components.formatUsd
import java.util.Locale
import kotlin.math.roundToLong

private enum class AdminSectionTab(val label: String, val icon: ImageVector) {
  USERS("Users", Icons.Filled.Groups),
  SUBSCRIPTIONS("Subscriptions", Icons.Filled.CardMembership),
  PACKS("Packs", Icons.Filled.FitnessCenter),
  PRICING("Pricing", Icons.Filled.AttachMoney),
  REVENUE("Revenue", Icons.Filled.Payments),
}

@Composable
fun AdminScreen(
  data: FormeviaFitnessData,
  onSaveStoreSettings: (String, String, Long, Long) -> Unit,
  onSaveWorkoutPack:
    (WorkoutPack?, String, String, String, String, Long, Long, String, String, Boolean) -> Unit,
  onDeleteWorkoutPack: (WorkoutPack) -> Unit,
  onChangeUserRole: (UserProfile, UserRole) -> Unit,
  onAssignCoach: (UserProfile, CoachListing?) -> Unit,
  onGrantSubscription: (UserProfile, WorkoutPack, Boolean) -> Unit,
  onToggleSubscriptionStatus: (PurchaseRecord) -> Unit,
  onDeleteSubscriptionRecord: (PurchaseRecord) -> Unit,
  modifier: Modifier = Modifier,
) {
  var adminTab by rememberSaveable { mutableIntStateOf(0) }
  var editingPack by remember { mutableStateOf<WorkoutPack?>(null) }
  var showCreatePackDialog by rememberSaveable { mutableStateOf(false) }

  val totalRevenueCents =
    remember(data.purchases) {
      data.purchases.filter { it.status == "completed" }.sumOf { it.amountCents }
    }
  val activePackSubsCount =
    remember(data.purchases) {
      data.purchases.count { it.purchaseType == "workout_pack" && it.status == "completed" }
    }
  val coachCount = remember(data.allUsers) { data.allUsers.count { it.roleEnum == UserRole.COACH } }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 780.dp)) {
      Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val headerBrush =
          Brush.linearGradient(
            colors =
              listOf(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.tertiaryContainer,
              )
          )
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.large)
              .background(headerBrush)
              .padding(16.dp)
              .testTag("admin_header_banner")
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.AdminPanelSettings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "OWNER ADMIN CONSOLE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            Text(
              text = "Platform & Access Control",
              style = MaterialTheme.typography.displayMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
              text =
                "Manage registered users, assign Coach or Client roles, and control active workout pack subscriptions.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AdminKpiTile(
            label = "Users",
            value = data.allUsers.size.toString(),
            modifier = Modifier.weight(1f).testTag("admin_kpi_users"),
          )
          AdminKpiTile(
            label = "Coaches",
            value = coachCount.toString(),
            modifier = Modifier.weight(1f).testTag("admin_kpi_coaches"),
          )
          AdminKpiTile(
            label = "Active Subs",
            value = activePackSubsCount.toString(),
            modifier = Modifier.weight(1f).testTag("admin_kpi_subs"),
          )
          AdminKpiTile(
            label = "Revenue",
            value = formatUsd(totalRevenueCents),
            modifier = Modifier.weight(1f).testTag("admin_kpi_revenue"),
          )
        }

        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          itemsIndexed(AdminSectionTab.entries) { idx, tab ->
            val selected = adminTab == idx
            FilterChip(
              selected = selected,
              onClick = { adminTab = idx },
              leadingIcon = {
                Icon(
                  imageVector = tab.icon,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              label = { Text(tab.label, style = MaterialTheme.typography.labelLarge) },
              shape = CircleShape,
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primary,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                  selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                ),
              modifier = Modifier.heightIn(min = 48.dp).testTag("admin_tab_$idx"),
            )
          }
        }
      }

      when (adminTab) {
        0 ->
          UsersManagerTab(
            users = data.allUsers,
            coaches = data.coaches,
            workoutPacks = data.workoutPacks,
            purchases = data.purchases,
            onChangeRole = onChangeUserRole,
            onAssignCoach = onAssignCoach,
            onGrantSubscription = onGrantSubscription,
            onToggleSubscriptionStatus = onToggleSubscriptionStatus,
            onDeleteSubscriptionRecord = onDeleteSubscriptionRecord,
          )
        1 ->
          SubscriptionsManagerTab(
            users = data.allUsers,
            workoutPacks = data.workoutPacks,
            purchases = data.purchases,
            onGrantSubscription = onGrantSubscription,
            onToggleSubscriptionStatus = onToggleSubscriptionStatus,
            onDeleteSubscriptionRecord = onDeleteSubscriptionRecord,
          )
        2 ->
          WorkoutsManagerTab(
            packs = data.workoutPacks,
            onNewPack = { showCreatePackDialog = true },
            onEditPack = { editingPack = it },
            onDeletePack = onDeleteWorkoutPack,
          )
        3 ->
          PricingControlTab(
            data = data,
            onSave = onSaveStoreSettings,
          )
        else ->
          RevenueLedgerTab(
            totalRevenueCents = totalRevenueCents,
            data = data,
          )
      }
    }
  }

  if (showCreatePackDialog || editingPack != null) {
    WorkoutPackEditorDialog(
      existing = editingPack,
      onDismiss = {
        showCreatePackDialog = false
        editingPack = null
      },
      onSave = { title, subtitle, category, difficulty, weeks, priceCents, exercises, imageKey, published ->
        onSaveWorkoutPack(
          editingPack,
          title,
          subtitle,
          category,
          difficulty,
          weeks,
          priceCents,
          exercises,
          imageKey,
          published,
        )
        showCreatePackDialog = false
        editingPack = null
      },
    )
  }
}

@Composable
private fun AdminKpiTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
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

@Composable
private fun PricingControlTab(
  data: FormeviaFitnessData,
  onSave: (String, String, Long, Long) -> Unit,
) {
  var tagline by rememberSaveable(data.storeSettings.appTagline) {
    mutableStateOf(data.storeSettings.appTagline)
  }
  var announcement by rememberSaveable(data.storeSettings.announcement) {
    mutableStateOf(data.storeSettings.announcement)
  }
  var downloadDollars by rememberSaveable(data.storeSettings.downloadPriceCents) {
    mutableStateOf(String.format(Locale.US, "%.2f", data.storeSettings.downloadPriceCents / 100.0))
  }
  var coachDollars by rememberSaveable(data.storeSettings.coachUpgradePriceCents) {
    mutableStateOf(
      String.format(Locale.US, "%.2f", data.storeSettings.coachUpgradePriceCents / 100.0)
    )
  }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors =
          CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(text = "Live App & Monetization Controls", style = MaterialTheme.typography.titleLarge)
          OutlinedTextField(
            value = tagline,
            onValueChange = { tagline = it },
            label = { Text("Hero App Tagline") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_tagline_input"),
          )
          OutlinedTextField(
            value = announcement,
            onValueChange = { announcement = it },
            label = { Text("Top Announcement Banner") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = downloadDollars,
              onValueChange = { downloadDollars = it },
              label = { Text("App Download ($)") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("admin_download_price_input"),
            )
            OutlinedTextField(
              value = coachDollars,
              onValueChange = { coachDollars = it },
              label = { Text("Coach Tier ($)") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("admin_coach_price_input"),
            )
          }
          Button(
            onClick = {
              val dlCents = ((downloadDollars.toDoubleOrNull() ?: 2.0) * 100.0).roundToLong()
              val coachCents = ((coachDollars.toDoubleOrNull() ?: 5.99) * 100.0).roundToLong()
              onSave(tagline, announcement, dlCents, coachCents)
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_save_pricing_btn"),
          ) {
            Icon(
              imageVector = Icons.Filled.Save,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Publish Changes Live")
          }
        }
      }
    }

    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
          Icon(
            imageVector = Icons.Filled.Storefront,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
              text = "Play Store & App Store Publishing Notes",
              style = MaterialTheme.typography.titleSmall,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text =
                "• Set the ${formatUsd(data.storeSettings.downloadPriceCents)} Paid App download charge in Google Play Console (App pricing) & App Store Connect.\n" +
                  "• Map the ${formatUsd(data.storeSettings.coachUpgradePriceCents)} Coach Upgrade and Workout Pack IDs to Google Play Billing / StoreKit products for store-reviewed transactions.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WorkoutsManagerTab(
  packs: List<WorkoutPack>,
  onNewPack: () -> Unit,
  onEditPack: (WorkoutPack) -> Unit,
  onDeletePack: (WorkoutPack) -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Button(
        onClick = onNewPack,
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_new_pack_btn"),
      ) {
        Icon(
          imageVector = Icons.Filled.Add,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Create New In-App Workout Pack")
      }
    }
    items(packs, key = { it.id }) { pack ->
      Card(
        shape = MaterialTheme.shapes.medium,
        colors =
          CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(text = pack.title, style = MaterialTheme.typography.titleMedium)
            Text(
              text =
                "${formatUsd(pack.priceCents)} • ${pack.category} • " +
                  if (pack.published) "Published" else "Draft",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.secondary,
            )
          }
          IconButton(
            onClick = { onEditPack(pack) },
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(imageVector = Icons.Filled.Edit, contentDescription = "Edit pack")
          }
          IconButton(
            onClick = { onDeletePack(pack) },
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = "Delete pack",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RevenueLedgerTab(
  totalRevenueCents: Long,
  data: FormeviaFitnessData,
) {
  val completedPurchases =
    remember(data.purchases) { data.purchases.filter { it.status == "completed" } }
  val coachUpgrades = completedPurchases.count { it.purchaseType == "coach_upgrade" }
  val packSales = completedPurchases.count { it.purchaseType == "workout_pack" }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
      ) {
        Column(modifier = Modifier.padding(18.dp).fillMaxWidth()) {
          Text(
            text = "TOTAL ACTIVE IN-APP REVENUE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = formatUsd(totalRevenueCents),
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "$coachUpgrades Coach Upgrades • $packSales Active Workout Pack Sales",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
          )
        }
      }
    }

    if (data.purchases.isEmpty()) {
      item {
        Text(
          text = "No in-app purchases recorded yet.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      items(data.purchases, key = { it.id }) { purchase ->
        val isRevoked = purchase.status != "completed"
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainerLowest,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text =
                  if (isRevoked) "${purchase.itemTitle} (Revoked)"
                  else purchase.itemTitle,
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                text = "${purchase.userName} (${purchase.userEmail})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = formatUsd(purchase.amountCents),
              style = MaterialTheme.typography.titleMedium,
              color =
                if (isRevoked) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.secondary,
            )
          }
        }
      }
    }
  }
}
