package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.UserRole
import com.example.data.model.WorkoutPack
import com.example.ui.FormeviaFitnessData
import com.example.ui.components.WorkoutDrawableImage
import com.example.ui.components.WorkoutPackCard
import com.example.ui.components.WorkoutPackEditorDialog
import com.example.ui.components.formatUsd

private enum class PackSortOrder(val label: String) {
  PRICE_ASC("Price: Low"),
  DURATION_DESC("Longest"),
  TITLE_ASC("A–Z"),
}

@Composable
fun ExplorePacksScreen(
  data: FormeviaFitnessData,
  onPurchasePack: (WorkoutPack) -> Unit,
  onStartWorkout: (String, List<String>) -> Unit,
  onSaveWorkoutPack:
    (WorkoutPack?, String, String, String, String, Long, Long, String, String, Boolean) -> Unit,
  onTogglePackPublished: (WorkoutPack) -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var selectedCategory by rememberSaveable { mutableStateOf("All") }
  var sortOrder by rememberSaveable { mutableStateOf(PackSortOrder.PRICE_ASC) }
  var pendingPurchasePack by remember { mutableStateOf<WorkoutPack?>(null) }
  var inspectedPack by remember { mutableStateOf<WorkoutPack?>(null) }
  var editingPack by remember { mutableStateOf<WorkoutPack?>(null) }
  var showCreatePackDialog by rememberSaveable { mutableStateOf(false) }

  val isAdmin = data.effectiveRole == UserRole.ADMIN

  val categories =
    remember(data.workoutPacks, isAdmin) {
      val dynamic = data.workoutPacks.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
      val base =
        if (isAdmin) listOf("All", "Available", "Unlocked", "Drafts")
        else listOf("All", "Available", "Unlocked")
      base + dynamic
    }

  val filteredPacks =
    remember(data.workoutPacks, data.unlockedPackIds, searchQuery, selectedCategory, sortOrder) {
      val matching =
        data.workoutPacks.filter { pack ->
          val isUnlocked = data.unlockedPackIds.contains(pack.id)
          val matchesCategory =
            when (selectedCategory) {
              "All" -> true
              "Available" -> !isUnlocked
              "Unlocked" -> isUnlocked
              "Drafts" -> !pack.published
              else -> pack.category.equals(selectedCategory, ignoreCase = true)
            }
          val q = searchQuery.trim()
          val matchesQuery =
            q.isEmpty() ||
              pack.title.contains(q, ignoreCase = true) ||
              pack.subtitle.contains(q, ignoreCase = true) ||
              pack.category.contains(q, ignoreCase = true) ||
              pack.difficulty.contains(q, ignoreCase = true)
          matchesCategory && matchesQuery
        }

      when (sortOrder) {
        PackSortOrder.PRICE_ASC -> matching.sortedBy { it.priceCents }
        PackSortOrder.DURATION_DESC -> matching.sortedByDescending { it.durationWeeks }
        PackSortOrder.TITLE_ASC -> matching.sortedBy { it.title.lowercase() }
      }
    }

  val featuredPack =
    remember(filteredPacks, data.unlockedPackIds, selectedCategory, searchQuery) {
      if (selectedCategory == "All" && searchQuery.isBlank() && filteredPacks.size > 1) {
        filteredPacks.firstOrNull { !data.unlockedPackIds.contains(it.id) && it.published }
          ?: filteredPacks.firstOrNull()
      } else {
        null
      }
    }

  val gridPacks =
    remember(filteredPacks, featuredPack) {
      if (featuredPack != null) filteredPacks.filterNot { it.id == featuredPack.id }
      else filteredPacks
    }

  BoxWithConstraints(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    val gridColumns = if (maxWidth >= 600.dp) 2 else 1

    Column(modifier = Modifier.fillMaxSize().widthIn(max = 880.dp)) {
      Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Explore Packs",
              style = MaterialTheme.typography.displayMedium,
              modifier = Modifier.testTag("explore_packs_heading"),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text =
                "Browse workout programs synced from Cloud Firestore. Unlock any pack once to train anytime.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (isAdmin) {
            Spacer(modifier = Modifier.width(8.dp))
            Button(
              onClick = { showCreatePackDialog = true },
              shape = CircleShape,
              modifier = Modifier.heightIn(min = 48.dp).testTag("store_add_pack_btn"),
            ) {
              Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text("New Pack")
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Live Firestore Catalog Summary Strip + Sort Toggle
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          StoreStatPill(
            label = "${data.workoutPacks.size} Packs",
            modifier = Modifier.weight(1f),
          )
          StoreStatPill(
            label = "${data.unlockedPackIds.size} Unlocked",
            modifier = Modifier.weight(1f),
          )
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.CloudDone,
                contentDescription = "Synced with Firestore",
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = "Firestore",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
          Surface(
            onClick = {
              val nextIdx = (sortOrder.ordinal + 1) % PackSortOrder.entries.size
              sortOrder = PackSortOrder.entries[nextIdx]
            },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.testTag("explore_packs_sort_btn"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.Sort,
                contentDescription = "Change pack sort order",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = sortOrder.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search workout packs, strength, HIIT, mobility…") },
          leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          shape = CircleShape,
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
          modifier = Modifier.fillMaxWidth().testTag("workouts_search_field"),
        )
      }

      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(categories) { category ->
          FilterChip(
            selected = selectedCategory == category,
            onClick = { selectedCategory = category },
            label = { Text(category) },
            shape = CircleShape,
            modifier = Modifier.testTag("store_filter_$category"),
          )
        }
      }

      if (filteredPacks.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxSize().padding(28.dp),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("explore_packs_empty_state"),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.FitnessCenter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(34.dp),
              )
              Text(text = "No workout packs found", style = MaterialTheme.typography.titleLarge)
              Text(
                text =
                  when {
                    selectedCategory == "Unlocked" ->
                      "You haven't unlocked a pack yet. Browse All packs to unlock your first training program."
                    isAdmin ->
                      "Tap \"New Pack\" above to publish a program directly to Firestore."
                    else -> "Try clearing your search or switching category filters."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        LazyVerticalGrid(
          columns = GridCells.Fixed(gridColumns),
          contentPadding = PaddingValues(16.dp),
          horizontalArrangement = Arrangement.spacedBy(16.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
          modifier = Modifier.fillMaxSize().testTag("workouts_store_grid"),
        ) {
          if (featuredPack != null) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "featured_${featuredPack.id}") {
              val unlocked = data.unlockedPackIds.contains(featuredPack.id)
              FeaturedWorkoutPackBanner(
                pack = featuredPack,
                isUnlocked = unlocked,
                onCardClick = { inspectedPack = featuredPack },
                onPrimaryAction = {
                  if (unlocked) {
                    onStartWorkout(featuredPack.title, featuredPack.exercises)
                  } else {
                    pendingPurchasePack = featuredPack
                  }
                },
              )
            }
          }

          items(gridPacks, key = { it.id }) { pack ->
            val unlocked = data.unlockedPackIds.contains(pack.id)
            WorkoutPackCard(
              pack = pack,
              isUnlocked = unlocked,
              onCardClick = { inspectedPack = pack },
              onPrimaryAction = {
                if (unlocked) {
                  onStartWorkout(pack.title, pack.exercises)
                } else {
                  pendingPurchasePack = pack
                }
              },
              onAdminEdit = if (isAdmin) ({ editingPack = pack }) else null,
              onAdminTogglePublish = if (isAdmin) ({ onTogglePackPublished(pack) }) else null,
            )
          }
        }
      }
    }
  }

  inspectedPack?.let { pack ->
    val unlocked = data.unlockedPackIds.contains(pack.id)
    WorkoutPackDetailSheet(
      pack = pack,
      isUnlocked = unlocked,
      isAdmin = isAdmin,
      onDismiss = { inspectedPack = null },
      onPrimaryAction = {
        inspectedPack = null
        if (unlocked) {
          onStartWorkout(pack.title, pack.exercises)
        } else {
          pendingPurchasePack = pack
        }
      },
      onAdminEdit = {
        inspectedPack = null
        editingPack = pack
      },
      onAdminTogglePublish = {
        inspectedPack = null
        onTogglePackPublished(pack)
      },
    )
  }

  pendingPurchasePack?.let { pack ->
    val priceDisplay =
      if (pack.priceCents <= 0L) "Free" else formatUsd(pack.priceCents)
    AlertDialog(
      onDismissRequest = { pendingPurchasePack = null },
      title = { Text("Unlock ${pack.title}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text =
              "Program price: $priceDisplay • ${pack.durationWeeks} weeks • ${pack.exercises.size} guided exercises.",
            style = MaterialTheme.typography.bodyMedium,
          )
          Text(
            text =
              if (pack.priceCents <= 0L)
                "Unlocking records your access in Cloud Firestore so ${pack.title} remains available across your account."
              else
                "Continue to Stripe Checkout ($priceDisplay) to unlock ${pack.title} across your Formevia account.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onPurchasePack(pack)
            pendingPurchasePack = null
          },
          modifier = Modifier.testTag("confirm_pack_purchase_btn"),
        ) {
          Text(
            if (pack.priceCents <= 0L) "Unlock Free"
            else "Continue to Stripe • $priceDisplay"
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingPurchasePack = null }) { Text("Cancel") }
      },
    )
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
fun WorkoutsStoreScreen(
  data: FormeviaFitnessData,
  onPurchasePack: (WorkoutPack) -> Unit,
  onStartWorkout: (String, List<String>) -> Unit,
  onSaveWorkoutPack:
    (WorkoutPack?, String, String, String, String, Long, Long, String, String, Boolean) -> Unit,
  onTogglePackPublished: (WorkoutPack) -> Unit,
  modifier: Modifier = Modifier,
) {
  ExplorePacksScreen(
    data = data,
    onPurchasePack = onPurchasePack,
    onStartWorkout = onStartWorkout,
    onSaveWorkoutPack = onSaveWorkoutPack,
    onTogglePackPublished = onTogglePackPublished,
    modifier = modifier,
  )
}

@Composable
private fun FeaturedWorkoutPackBanner(
  pack: WorkoutPack,
  isUnlocked: Boolean,
  onCardClick: () -> Unit,
  onPrimaryAction: () -> Unit,
) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(216.dp)
        .clip(MaterialTheme.shapes.large)
        .clickable(onClick = onCardClick)
        .testTag("featured_pack_banner_${pack.id}")
  ) {
    WorkoutDrawableImage(
      imageKey = pack.imageKey,
      contentDescription = pack.title,
      modifier = Modifier.fillMaxSize(),
    )
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(Color.Black.copy(alpha = 0.2f), Color.Black.copy(alpha = 0.84f))
            )
          )
    )
    Row(
      modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(13.dp),
          )
          Text(
            text = "FEATURED PACK",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }
      Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.55f),
      ) {
        Text(
          text = "${pack.category} • ${pack.durationWeeks}W",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    }

    Column(
      modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = pack.title,
        style = MaterialTheme.typography.headlineMedium,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = pack.subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = Color.White.copy(alpha = 0.86f),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${pack.difficulty} • ${pack.exercises.size} exercises",
          style = MaterialTheme.typography.labelMedium,
          color = Color.White.copy(alpha = 0.9f),
        )
        Button(
          onClick = onPrimaryAction,
          shape = CircleShape,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          modifier =
            Modifier.heightIn(min = 48.dp)
              .testTag(if (isUnlocked) "start_pack_${pack.id}" else "buy_pack_${pack.id}"),
        ) {
          Icon(
            imageVector = if (isUnlocked) Icons.Filled.PlayArrow else Icons.Filled.LockOpen,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text =
              when {
                isUnlocked -> "Start Workout"
                pack.priceCents <= 0L -> "Unlock Free"
                else -> "Unlock • ${formatUsd(pack.priceCents)}"
              }
          )
        }
      }
    }
  }
}

@Composable
private fun StoreStatPill(label: String, modifier: Modifier = Modifier) {
  Surface(
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkoutPackDetailSheet(
  pack: WorkoutPack,
  isUnlocked: Boolean,
  isAdmin: Boolean,
  onDismiss: () -> Unit,
  onPrimaryAction: () -> Unit,
  onAdminEdit: () -> Unit,
  onAdminTogglePublish: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(modifier = Modifier.fillMaxWidth().height(170.dp)) {
        WorkoutDrawableImage(
          imageKey = pack.imageKey,
          contentDescription = pack.title,
          modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.large),
        )
        Surface(
          shape = CircleShape,
          color =
            if (isUnlocked) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.94f),
          modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
        ) {
          Text(
            text =
              when {
                isUnlocked -> "UNLOCKED"
                pack.priceCents <= 0L -> "FREE"
                else -> formatUsd(pack.priceCents)
              },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color =
              if (isUnlocked) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "${pack.category.uppercase()} • ${pack.difficulty.uppercase()} • ${pack.durationWeeks} WEEKS",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.secondary,
        )
        Text(text = pack.title, style = MaterialTheme.typography.headlineLarge)
        Text(
          text = pack.subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Text(
        text = "Included Exercises (${pack.exercises.size})",
        style = MaterialTheme.typography.titleMedium,
      )
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        pack.exercises.forEachIndexed { index, exercise ->
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "${index + 1}. $exercise",
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
        }
      }

      if (isUnlocked) {
        Button(
          onClick = onPrimaryAction,
          shape = CircleShape,
          modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Start Guided Workout")
        }
      } else {
        FilledTonalButton(
          onClick = onPrimaryAction,
          shape = CircleShape,
          modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.LockOpen,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            if (pack.priceCents <= 0L) "Unlock Free"
            else "Unlock In-App • ${formatUsd(pack.priceCents)}"
          )
        }
      }

      if (isAdmin) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onAdminEdit,
            shape = CircleShape,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Edit,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Edit Pack")
          }
          OutlinedButton(
            onClick = onAdminTogglePublish,
            shape = CircleShape,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Icon(
              imageVector =
                if (pack.published) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (pack.published) "Unpublish" else "Publish")
          }
        }
      }
    }
  }
}
