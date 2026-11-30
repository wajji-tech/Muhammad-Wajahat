package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CoachListing
import com.example.data.model.FormeviaConstants
import com.example.data.model.PurchaseRecord
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.WorkoutPack
import java.text.DateFormat
import java.util.Locale

private enum class UserRoleFilter(val label: String, val tag: String) {
  ALL("All", "all"),
  CLIENT("Clients", "client"),
  COACH("Coaches", "coach"),
  ADMIN("Admins", "admin"),
}

private enum class SubscriptionStatusFilter(val label: String, val tag: String) {
  ACTIVE("Active", "active"),
  ALL("All", "all"),
  REVOKED("Revoked", "revoked"),
}

@Composable
fun UsersManagerTab(
  users: List<UserProfile>,
  coaches: List<CoachListing>,
  workoutPacks: List<WorkoutPack>,
  purchases: List<PurchaseRecord>,
  onChangeRole: (UserProfile, UserRole) -> Unit,
  onAssignCoach: (UserProfile, CoachListing?) -> Unit,
  onGrantSubscription: (UserProfile, WorkoutPack, Boolean) -> Unit,
  onToggleSubscriptionStatus: (PurchaseRecord) -> Unit,
  onDeleteSubscriptionRecord: (PurchaseRecord) -> Unit,
) {
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var roleFilter by rememberSaveable { mutableStateOf(UserRoleFilter.ALL) }
  var managedUserId by rememberSaveable { mutableStateOf<String?>(null) }

  val packSubscriptionsByUser =
    remember(purchases) {
      purchases.filter { it.purchaseType == "workout_pack" }.groupBy { it.userId }
    }

  val filteredUsers =
    remember(users, searchQuery, roleFilter) {
      val q = searchQuery.trim()
      users.filter { user ->
        val matchesRole =
          when (roleFilter) {
            UserRoleFilter.ALL -> true
            UserRoleFilter.CLIENT -> user.roleEnum == UserRole.CLIENT
            UserRoleFilter.COACH -> user.roleEnum == UserRole.COACH
            UserRoleFilter.ADMIN -> user.roleEnum == UserRole.ADMIN
          }
        val matchesQuery =
          q.isEmpty() ||
            user.displayName.contains(q, ignoreCase = true) ||
            user.email.contains(q, ignoreCase = true) ||
            user.fitnessGoal.contains(q, ignoreCase = true) ||
            user.assignedCoachName.contains(q, ignoreCase = true)
        matchesRole && matchesQuery
      }
    }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Registered Users (${filteredUsers.size}/${users.size})",
            style = MaterialTheme.typography.titleLarge,
          )
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Text(
              text = "${users.count { it.roleEnum == UserRole.COACH }} Coaches • ${users.count { it.roleEnum == UserRole.CLIENT }} Clients",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }

        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search by name, email, or goal…") },
          leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          shape = CircleShape,
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
          modifier = Modifier.fillMaxWidth().testTag("admin_users_search_input"),
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(UserRoleFilter.entries) { filter ->
            val count =
              when (filter) {
                UserRoleFilter.ALL -> users.size
                UserRoleFilter.CLIENT -> users.count { it.roleEnum == UserRole.CLIENT }
                UserRoleFilter.COACH -> users.count { it.roleEnum == UserRole.COACH }
                UserRoleFilter.ADMIN -> users.count { it.roleEnum == UserRole.ADMIN }
              }
            FilterChip(
              selected = roleFilter == filter,
              onClick = { roleFilter = filter },
              label = { Text("${filter.label} ($count)") },
              shape = CircleShape,
              modifier = Modifier.testTag("admin_users_filter_${filter.tag}"),
            )
          }
        }
      }
    }

    if (filteredUsers.isEmpty()) {
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("admin_users_empty_state"),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Groups,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(36.dp),
            )
            Text(
              text =
                if (users.isEmpty()) "No registered users synced yet"
                else "No users match your search or filter",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "Users appear here automatically once they sign in with Google.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(filteredUsers, key = { it.userId }) { user ->
        val userSubscriptions = packSubscriptionsByUser[user.userId].orEmpty()
        AdminUserCard(
          user = user,
          coaches = coaches,
          userSubscriptions = userSubscriptions,
          onChangeRole = { newRole -> onChangeRole(user, newRole) },
          onAssignCoach = { coach -> onAssignCoach(user, coach) },
          onManagePacks = { managedUserId = user.userId },
        )
      }
    }
  }

  val targetUser = managedUserId?.let { id -> users.firstOrNull { it.userId == id } }
  if (targetUser != null) {
    UserPackSubscriptionsSheet(
      user = targetUser,
      workoutPacks = workoutPacks,
      userSubscriptions = packSubscriptionsByUser[targetUser.userId].orEmpty(),
      onGrantSubscription = { pack, comp -> onGrantSubscription(targetUser, pack, comp) },
      onToggleSubscriptionStatus = onToggleSubscriptionStatus,
      onDeleteSubscriptionRecord = onDeleteSubscriptionRecord,
      onDismiss = { managedUserId = null },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminUserCard(
  user: UserProfile,
  coaches: List<CoachListing>,
  userSubscriptions: List<PurchaseRecord>,
  onChangeRole: (UserRole) -> Unit,
  onAssignCoach: (CoachListing?) -> Unit,
  onManagePacks: () -> Unit,
) {
  var showCoachMenu by remember { mutableStateOf(false) }
  val isOwnerAccount =
    user.email.equals(FormeviaConstants.OWNER_ADMIN_EMAIL, ignoreCase = true)
  val activePacks =
    remember(userSubscriptions) { userSubscriptions.filter { it.status == "completed" } }
  val initials =
    remember(user.displayName) {
      user.displayName
        .trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "U" }
    }

  Card(
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth().testTag("admin_user_card_${user.userId}"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = CircleShape,
          color =
            when (user.roleEnum) {
              UserRole.ADMIN -> MaterialTheme.colorScheme.primaryContainer
              UserRole.COACH -> MaterialTheme.colorScheme.secondaryContainer
              UserRole.CLIENT -> MaterialTheme.colorScheme.surfaceVariant
            },
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = initials,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color =
                when (user.roleEnum) {
                  UserRole.ADMIN -> MaterialTheme.colorScheme.onPrimaryContainer
                  UserRole.COACH -> MaterialTheme.colorScheme.onSecondaryContainer
                  UserRole.CLIENT -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = user.displayName.ifBlank { "Unnamed User" },
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (isOwnerAccount) {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.tertiaryContainer,
              ) {
                Text(
                  text = "OWNER",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
          }
          Text(
            text = user.email,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Surface(
          shape = CircleShape,
          color =
            when (user.roleEnum) {
              UserRole.ADMIN -> MaterialTheme.colorScheme.primaryContainer
              UserRole.COACH -> MaterialTheme.colorScheme.secondaryContainer
              UserRole.CLIENT -> MaterialTheme.colorScheme.surfaceVariant
            },
        ) {
          Text(
            text = user.roleEnum.label.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color =
              when (user.roleEnum) {
                UserRole.ADMIN -> MaterialTheme.colorScheme.onPrimaryContainer
                UserRole.COACH -> MaterialTheme.colorScheme.onSecondaryContainer
                UserRole.CLIENT -> MaterialTheme.colorScheme.onSurfaceVariant
              },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text =
            buildString {
              append("Goal: ${user.fitnessGoal.ifBlank { "General Fitness" }}")
              if (user.roleEnum == UserRole.CLIENT) {
                append(" • Coach: ")
                append(user.assignedCoachName.ifBlank { "Unassigned" })
              }
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
      }

      // Role Assignment Controls (Client / Coach / Admin)
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text =
            if (isOwnerAccount) "Role Assignment (Primary Owner Locked)"
            else "Assign Role (Coach / Client / Admin)",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          UserRole.entries.forEachIndexed { idx, roleOption ->
            val selected = user.roleEnum == roleOption
            SegmentedButton(
              selected = selected,
              enabled = !isOwnerAccount,
              onClick = {
                if (!selected) {
                  onChangeRole(roleOption)
                }
              },
              shape =
                SegmentedButtonDefaults.itemShape(
                  index = idx,
                  count = UserRole.entries.size,
                ),
              modifier =
                Modifier.heightIn(min = 48.dp)
                  .testTag("admin_role_${user.userId}_${roleOption.wireValue}"),
            ) {
              Text(roleOption.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Active Workout Pack Subscriptions Summary + Quick Action
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Active Pack Subscriptions (${activePacks.size})",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (activePacks.isEmpty()) {
          Text(
            text = "No active workout pack subscriptions yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            activePacks.forEach { sub ->
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = sub.itemTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }

      // Action Row: Manage Pack Subscriptions + Assign Coach (for Clients)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FilledTonalButton(
          onClick = onManagePacks,
          shape = CircleShape,
          modifier =
            Modifier.weight(1f)
              .heightIn(min = 48.dp)
              .testTag("admin_manage_user_packs_${user.userId}"),
        ) {
          Icon(
            imageVector = Icons.Filled.CardMembership,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text =
              if (activePacks.isEmpty()) "Grant Pack"
              else "Manage Packs (${activePacks.size})",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (user.roleEnum == UserRole.CLIENT && (coaches.isNotEmpty() || user.assignedCoachId.isNotBlank())) {
          Box(modifier = Modifier.weight(1f)) {
            OutlinedButton(
              onClick = { showCoachMenu = true },
              shape = CircleShape,
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("admin_assign_coach_${user.userId}"),
            ) {
              Icon(
                imageVector = Icons.Filled.SupervisorAccount,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text =
                  if (user.assignedCoachId.isBlank()) "Assign Coach"
                  else "Change Coach",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            DropdownMenu(
              expanded = showCoachMenu,
              onDismissRequest = { showCoachMenu = false },
            ) {
              if (user.assignedCoachId.isNotBlank()) {
                DropdownMenuItem(
                  text = { Text("Unassign Coach") },
                  onClick = {
                    onAssignCoach(null)
                    showCoachMenu = false
                  },
                )
              }
              coaches.forEach { coach ->
                DropdownMenuItem(
                  text = { Text("${coach.displayName} (${coach.specialty})") },
                  onClick = {
                    onAssignCoach(coach)
                    showCoachMenu = false
                  },
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun SubscriptionsManagerTab(
  users: List<UserProfile>,
  workoutPacks: List<WorkoutPack>,
  purchases: List<PurchaseRecord>,
  onGrantSubscription: (UserProfile, WorkoutPack, Boolean) -> Unit,
  onToggleSubscriptionStatus: (PurchaseRecord) -> Unit,
  onDeleteSubscriptionRecord: (PurchaseRecord) -> Unit,
) {
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var statusFilter by rememberSaveable { mutableStateOf(SubscriptionStatusFilter.ACTIVE) }
  var selectedPackId by rememberSaveable { mutableStateOf("ALL") }
  var showGrantDialog by rememberSaveable { mutableStateOf(false) }
  var pendingDeleteRecord by remember { mutableStateOf<PurchaseRecord?>(null) }

  val packSubscriptions =
    remember(purchases) { purchases.filter { it.purchaseType == "workout_pack" } }
  val activeCount = remember(packSubscriptions) { packSubscriptions.count { it.status == "completed" } }
  val compCount =
    remember(packSubscriptions) {
      packSubscriptions.count { it.status == "completed" && it.amountCents == 0L }
    }
  val revokedCount = remember(packSubscriptions) { packSubscriptions.count { it.status != "completed" } }

  val filteredSubscriptions =
    remember(packSubscriptions, searchQuery, statusFilter, selectedPackId) {
      val q = searchQuery.trim()
      packSubscriptions.filter { sub ->
        val matchesStatus =
          when (statusFilter) {
            SubscriptionStatusFilter.ALL -> true
            SubscriptionStatusFilter.ACTIVE -> sub.status == "completed"
            SubscriptionStatusFilter.REVOKED -> sub.status != "completed"
          }
        val matchesPack = selectedPackId == "ALL" || sub.itemId == selectedPackId
        val matchesQuery =
          q.isEmpty() ||
            sub.userName.contains(q, ignoreCase = true) ||
            sub.userEmail.contains(q, ignoreCase = true) ||
            sub.itemTitle.contains(q, ignoreCase = true)
        matchesStatus && matchesPack && matchesQuery
      }
    }

  val packById = remember(workoutPacks) { workoutPacks.associateBy { it.id } }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SubscriptionKpiPill(
          label = "Active",
          value = activeCount.toString(),
          modifier = Modifier.weight(1f).testTag("admin_subs_kpi_active"),
        )
        SubscriptionKpiPill(
          label = "Comp Grants",
          value = compCount.toString(),
          modifier = Modifier.weight(1f).testTag("admin_subs_kpi_comp"),
        )
        SubscriptionKpiPill(
          label = "Revoked",
          value = revokedCount.toString(),
          modifier = Modifier.weight(1f).testTag("admin_subs_kpi_revoked"),
        )
      }
    }

    item {
      Button(
        onClick = { showGrantDialog = true },
        enabled = users.isNotEmpty() && workoutPacks.isNotEmpty(),
        shape = CircleShape,
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("admin_grant_subscription_btn"),
      ) {
        Icon(
          imageVector = Icons.Filled.PersonAddAlt1,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Grant Workout Pack Subscription")
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search subscriber name, email, or pack…") },
          leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          shape = CircleShape,
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
          modifier = Modifier.fillMaxWidth().testTag("admin_subscriptions_search_input"),
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(SubscriptionStatusFilter.entries) { filter ->
            FilterChip(
              selected = statusFilter == filter,
              onClick = { statusFilter = filter },
              label = { Text(filter.label) },
              shape = CircleShape,
              modifier = Modifier.testTag("admin_subs_status_${filter.tag}"),
            )
          }
          item {
            FilterChip(
              selected = selectedPackId == "ALL",
              onClick = { selectedPackId = "ALL" },
              label = { Text("All Packs") },
              shape = CircleShape,
            )
          }
          items(workoutPacks, key = { "filter_${it.id}" }) { pack ->
            FilterChip(
              selected = selectedPackId == pack.id,
              onClick = {
                selectedPackId = if (selectedPackId == pack.id) "ALL" else pack.id
              },
              label = { Text(pack.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              shape = CircleShape,
            )
          }
        }
      }
    }

    if (filteredSubscriptions.isEmpty()) {
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("admin_subs_empty_state"),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.CardMembership,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(36.dp),
            )
            Text(
              text =
                if (packSubscriptions.isEmpty()) "No workout pack subscriptions yet"
                else "No subscriptions match this filter",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text =
                "Grant complimentary or standard workout pack access to any registered user above.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(filteredSubscriptions, key = { it.id }) { sub ->
        val pack = packById[sub.itemId]
        AdminSubscriptionCard(
          subscription = sub,
          imageKey = pack?.imageKey ?: "strength",
          onToggleStatus = { onToggleSubscriptionStatus(sub) },
          onDelete = { pendingDeleteRecord = sub },
        )
      }
    }
  }

  if (showGrantDialog) {
    GrantSubscriptionDialog(
      users = users,
      workoutPacks = workoutPacks,
      existingPurchases = packSubscriptions,
      onDismiss = { showGrantDialog = false },
      onConfirm = { user, pack, complimentary ->
        onGrantSubscription(user, pack, complimentary)
        showGrantDialog = false
      },
    )
  }

  pendingDeleteRecord?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingDeleteRecord = null },
      title = { Text("Remove Subscription Record?") },
      text = {
        Text(
          "This will permanently delete ${target.userName}'s record for \"${target.itemTitle}\". If currently active, they will immediately lose pack access."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteSubscriptionRecord(target)
            pendingDeleteRecord = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("admin_confirm_delete_sub_btn"),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteRecord = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun SubscriptionKpiPill(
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
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.headlineMedium,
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
private fun AdminSubscriptionCard(
  subscription: PurchaseRecord,
  imageKey: String,
  onToggleStatus: () -> Unit,
  onDelete: () -> Unit,
) {
  val isActive = subscription.status == "completed"
  val dateStr =
    remember(subscription.createdAt) {
      subscription.createdAt?.toDate()?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(it) }
        ?: "Just now"
    }

  Card(
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth().testTag("admin_subscription_card_${subscription.id}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        WorkoutDrawableImage(
          imageKey = imageKey,
          contentDescription = subscription.itemTitle,
          modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = subscription.itemTitle,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${subscription.userName} • ${subscription.userEmail}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val providerLabel =
            when (subscription.paymentProvider) {
              "stripe" ->
                if (subscription.paymentIntentId.isNotBlank())
                  "Stripe (${subscription.paymentIntentId.take(14)})"
                else "Stripe"
              "admin_grant" -> "Admin Grant"
              "free" -> "Free"
              else -> "In-App"
            }
          Text(
            text =
              if (subscription.amountCents == 0L) "Complimentary ($0) • $providerLabel • $dateStr"
              else "${formatUsd(subscription.amountCents)} • $providerLabel • $dateStr",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
          )
        }

        Surface(
          shape = CircleShape,
          color =
            if (isActive) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.errorContainer,
        ) {
          Text(
            text = if (isActive) "ACTIVE" else "REVOKED",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color =
              if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (isActive) {
          OutlinedButton(
            onClick = onToggleStatus,
            shape = CircleShape,
            colors =
              ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .testTag("admin_revoke_sub_${subscription.id}"),
          ) {
            Icon(
              imageVector = Icons.Filled.Block,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Revoke Access")
          }
        } else {
          FilledTonalButton(
            onClick = onToggleStatus,
            shape = CircleShape,
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .testTag("admin_reactivate_sub_${subscription.id}"),
          ) {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Reactivate")
          }
        }

        IconButton(
          onClick = onDelete,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .testTag("admin_delete_sub_${subscription.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "Delete subscription record",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }
}

@Composable
private fun GrantSubscriptionDialog(
  users: List<UserProfile>,
  workoutPacks: List<WorkoutPack>,
  existingPurchases: List<PurchaseRecord>,
  onDismiss: () -> Unit,
  onConfirm: (UserProfile, WorkoutPack, Boolean) -> Unit,
) {
  var selectedUser by remember { mutableStateOf(users.firstOrNull()) }
  var selectedPack by remember { mutableStateOf(workoutPacks.firstOrNull()) }
  var showUserMenu by remember { mutableStateOf(false) }
  var showPackMenu by remember { mutableStateOf(false) }
  var complimentary by remember { mutableStateOf(true) }

  val alreadyActive =
    remember(selectedUser, selectedPack, existingPurchases) {
      val uid = selectedUser?.userId ?: return@remember false
      val pid = selectedPack?.id ?: return@remember false
      existingPurchases.any {
        it.userId == uid && it.itemId == pid && it.status == "completed"
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Grant Workout Pack") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Activate a workout pack subscription directly for any registered user.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Box {
          OutlinedButton(
            onClick = { showUserMenu = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
          ) {
            Text(
              text =
                selectedUser?.let { "${it.displayName} (${it.roleEnum.label})" }
                  ?: "Select User",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          }
          DropdownMenu(
            expanded = showUserMenu,
            onDismissRequest = { showUserMenu = false },
          ) {
            users.forEach { user ->
              DropdownMenuItem(
                text = { Text("${user.displayName} • ${user.email}") },
                onClick = {
                  selectedUser = user
                  showUserMenu = false
                },
              )
            }
          }
        }

        Box {
          OutlinedButton(
            onClick = { showPackMenu = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
          ) {
            Text(
              text =
                selectedPack?.let { "${it.title} (${formatUsd(it.priceCents)})" }
                  ?: "Select Workout Pack",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          }
          DropdownMenu(
            expanded = showPackMenu,
            onDismissRequest = { showPackMenu = false },
          ) {
            workoutPacks.forEach { pack ->
              DropdownMenuItem(
                text = { Text("${pack.title} • ${formatUsd(pack.priceCents)}") },
                onClick = {
                  selectedPack = pack
                  showPackMenu = false
                },
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Complimentary Access ($0)", style = MaterialTheme.typography.titleSmall)
            Text(
              text =
                if (complimentary) "Admin gift • recorded as $0.00"
                else "Recorded at ${formatUsd(selectedPack?.priceCents ?: 0L)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(checked = complimentary, onCheckedChange = { complimentary = it })
        }

        if (alreadyActive) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.tertiaryContainer,
          ) {
            Text(
              text = "${selectedUser?.displayName} already has an active subscription to ${selectedPack?.title}.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val u = selectedUser
          val p = selectedPack
          if (u != null && p != null) {
            onConfirm(u, p, complimentary)
          }
        },
        enabled = selectedUser != null && selectedPack != null && !alreadyActive,
        modifier = Modifier.testTag("admin_confirm_grant_sub_btn"),
      ) {
        Text("Activate Pack")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UserPackSubscriptionsSheet(
  user: UserProfile,
  workoutPacks: List<WorkoutPack>,
  userSubscriptions: List<PurchaseRecord>,
  onGrantSubscription: (WorkoutPack, Boolean) -> Unit,
  onToggleSubscriptionStatus: (PurchaseRecord) -> Unit,
  onDeleteSubscriptionRecord: (PurchaseRecord) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val subsByPackId = remember(userSubscriptions) { userSubscriptions.groupBy { it.itemId } }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${user.displayName}'s Pack Subscriptions",
            style = MaterialTheme.typography.headlineSmall,
          )
          Text(
            text = "${user.email} • ${user.roleEnum.label}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Text(
            text = "${userSubscriptions.count { it.status == "completed" }} Active",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      if (workoutPacks.isEmpty()) {
        Text(
          text = "No workout packs configured in the catalog yet.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        workoutPacks.forEach { pack ->
          val records = subsByPackId[pack.id].orEmpty()
          val activeRecord = records.firstOrNull { it.status == "completed" }
          val revokedRecord = records.firstOrNull { it.status != "completed" }

          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  modifier = Modifier.weight(1f),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.FitnessCenter,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                  Column {
                    Text(text = pack.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                      text = "${pack.category} • ${formatUsd(pack.priceCents)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }

                when {
                  activeRecord != null -> {
                    Surface(
                      shape = CircleShape,
                      color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                      Text(
                        text = "ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      )
                    }
                  }
                  revokedRecord != null -> {
                    Surface(
                      shape = CircleShape,
                      color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                      Text(
                        text = "REVOKED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      )
                    }
                  }
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                when {
                  activeRecord != null -> {
                    OutlinedButton(
                      onClick = { onToggleSubscriptionStatus(activeRecord) },
                      shape = CircleShape,
                      colors =
                        ButtonDefaults.outlinedButtonColors(
                          contentColor = MaterialTheme.colorScheme.error
                        ),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                      Text("Revoke Access")
                    }
                  }
                  revokedRecord != null -> {
                    FilledTonalButton(
                      onClick = { onToggleSubscriptionStatus(revokedRecord) },
                      shape = CircleShape,
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                      Text("Reactivate")
                    }
                    OutlinedButton(
                      onClick = { onDeleteSubscriptionRecord(revokedRecord) },
                      shape = CircleShape,
                      modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                      Text("Remove")
                    }
                  }
                  else -> {
                    FilledTonalButton(
                      onClick = { onGrantSubscription(pack, true) },
                      shape = CircleShape,
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Grant Free")
                    }
                    if (pack.priceCents > 0L) {
                      OutlinedButton(
                        onClick = { onGrantSubscription(pack, false) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                      ) {
                        Text("Activate (${formatUsd(pack.priceCents)})")
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
