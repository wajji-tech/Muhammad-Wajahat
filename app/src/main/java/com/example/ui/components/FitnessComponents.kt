package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.UserRole
import com.example.data.model.WorkoutPack
import com.example.ui.ActiveWorkoutSession
import java.util.Locale

fun formatUsd(cents: Long): String {
  val dollars = cents / 100.0
  return if (cents % 100L == 0L) {
    "$${cents / 100}"
  } else {
    String.format(Locale.US, "$%.2f", dollars)
  }
}

@Composable
fun WorkoutDrawableImage(
  imageKey: String,
  contentDescription: String,
  modifier: Modifier = Modifier,
) {
  val resId =
    when (imageKey.lowercase(Locale.US)) {
      "strength" -> R.drawable.img_workout_strength
      "conditioning" -> R.drawable.img_workout_conditioning
      else -> R.drawable.img_fitness_hero
    }
  Image(
    painter = painterResource(id = resId),
    contentDescription = contentDescription,
    modifier = modifier,
    contentScale = ContentScale.Crop,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormeviaFitnessTopBar(
  role: UserRole,
  onOpenAccount: () -> Unit,
  messageCount: Int = 0,
  onOpenMessages: (() -> Unit)? = null,
  onOpenAiAssistant: (() -> Unit)? = null,
) {
  CenterAlignedTopAppBar(
    colors =
      TopAppBarDefaults.centerAlignedTopAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
        titleContentColor = MaterialTheme.colorScheme.onBackground,
      ),
    navigationIcon = {
      Surface(
        shape = CircleShape,
        color =
          when (role) {
            UserRole.ADMIN -> MaterialTheme.colorScheme.primaryContainer
            UserRole.COACH -> MaterialTheme.colorScheme.secondaryContainer
            UserRole.CLIENT -> MaterialTheme.colorScheme.surfaceVariant
          },
        modifier = Modifier.padding(start = 12.dp),
      ) {
        Text(
          text = role.label.uppercase(Locale.US),
          style = MaterialTheme.typography.labelSmall,
          color =
            when (role) {
              UserRole.ADMIN -> MaterialTheme.colorScheme.onPrimaryContainer
              UserRole.COACH -> MaterialTheme.colorScheme.onSecondaryContainer
              UserRole.CLIENT -> MaterialTheme.colorScheme.onSurfaceVariant
            },
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    },
    title = {
      Text(
        text = stringResource(R.string.brand_wordmark),
        style =
          MaterialTheme.typography.titleLarge.copy(
            letterSpacing = 3.5.sp,
            fontWeight = FontWeight.Bold,
          ),
      )
    },
    actions = {
      if (onOpenAiAssistant != null) {
        IconButton(
          onClick = onOpenAiAssistant,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("top_ai_assistant_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = "Open Formevia AI Coach",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
      if (onOpenMessages != null) {
        IconButton(
          onClick = onOpenMessages,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("top_messages_button"),
        ) {
          BadgedBox(
            badge = {
              if (messageCount > 0) {
                Badge {
                  Text(if (messageCount > 99) "99+" else messageCount.toString())
                }
              }
            }
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Chat,
              contentDescription = "Coaching Messages",
            )
          }
        }
      }
      IconButton(
        onClick = onOpenAccount,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("top_account_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.AccountCircle,
          contentDescription = "Account",
        )
      }
    },
  )
}

@Composable
fun WorkoutPackCard(
  pack: WorkoutPack,
  isUnlocked: Boolean,
  onPrimaryAction: () -> Unit,
  modifier: Modifier = Modifier,
  onCardClick: (() -> Unit)? = null,
  onAdminEdit: (() -> Unit)? = null,
  onAdminTogglePublish: (() -> Unit)? = null,
) {
  Card(
    onClick = { onCardClick?.invoke() ?: onPrimaryAction() },
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().testTag("workout_pack_card_${pack.id}"),
  ) {
    Column {
        Box(modifier = Modifier.fillMaxWidth().height(160.dp)) {
        WorkoutDrawableImage(
          imageKey = pack.imageKey,
          contentDescription = pack.title,
          modifier =
            Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)),
        )
        Row(
          modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
          ) {
            Text(
              text = pack.category.uppercase(Locale.US),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
          if (!pack.published) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.tertiaryContainer,
            ) {
              Text(
                text = "DRAFT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }
        }
        val priceBadgeText =
          when {
            isUnlocked -> "UNLOCKED"
            pack.priceCents <= 0L -> "FREE"
            else -> formatUsd(pack.priceCents)
          }
        Surface(
          shape = CircleShape,
          color =
            if (isUnlocked) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.94f),
          modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
        ) {
          Text(
            text = priceBadgeText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color =
              if (isUnlocked) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
          )
        }
      }

      Column(modifier = Modifier.padding(16.dp)) {
        Text(
          text = pack.title,
          style = MaterialTheme.typography.headlineMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = pack.subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = "${pack.difficulty} • ${pack.durationWeeks} Weeks • ${pack.exercises.size} Exercises",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.secondary,
        )

        if (pack.exercises.isNotEmpty()) {
          Spacer(modifier = Modifier.height(10.dp))
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            pack.exercises.take(3).forEach { ex ->
              Text(
                text = "• $ex",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (isUnlocked) {
            Button(
              onClick = onPrimaryAction,
              shape = CircleShape,
              modifier = Modifier.weight(1f).height(48.dp).testTag("start_pack_${pack.id}"),
            ) {
              Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Start Workout")
            }
          } else {
            FilledTonalButton(
              onClick = onPrimaryAction,
              shape = CircleShape,
              colors =
                ButtonDefaults.filledTonalButtonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              modifier = Modifier.weight(1f).height(48.dp).testTag("buy_pack_${pack.id}"),
            ) {
              Icon(
                imageVector = Icons.Filled.LockOpen,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                if (pack.priceCents <= 0L) "Unlock Free"
                else "Unlock • ${formatUsd(pack.priceCents)}"
              )
            }
          }

          if (onAdminTogglePublish != null) {
            IconButton(
              onClick = onAdminTogglePublish,
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("toggle_pub_${pack.id}"),
            ) {
              Icon(
                imageVector =
                  if (pack.published) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                contentDescription = if (pack.published) "Unpublish pack" else "Publish pack",
                tint = MaterialTheme.colorScheme.secondary,
              )
            }
          }
          if (onAdminEdit != null) {
            IconButton(
              onClick = onAdminEdit,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_pack_${pack.id}"),
            ) {
              Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "Edit workout pack",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun WorkoutPackEditorDialog(
  existing: WorkoutPack?,
  onDismiss: () -> Unit,
  onSave: (String, String, String, String, Long, Long, String, String, Boolean) -> Unit,
) {
  var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title ?: "") }
  var subtitle by rememberSaveable(existing?.id) { mutableStateOf(existing?.subtitle ?: "") }
  var category by rememberSaveable(existing?.id) { mutableStateOf(existing?.category ?: "Strength") }
  var difficulty by rememberSaveable(existing?.id) {
    mutableStateOf(existing?.difficulty ?: "Intermediate")
  }
  var weeksText by rememberSaveable(existing?.id) {
    mutableStateOf((existing?.durationWeeks ?: 6L).toString())
  }
  var priceDollars by rememberSaveable(existing?.id) {
    mutableStateOf(String.format(Locale.US, "%.2f", (existing?.priceCents ?: 999L) / 100.0))
  }
  var exercises by rememberSaveable(existing?.id) {
    mutableStateOf(
      existing?.exercises?.joinToString("\n")
        ?: "Squat • 4x8\nDumbbell Row • 4x10\nPlank • 3x45s"
    )
  }
  var imageKey by rememberSaveable(existing?.id) {
    mutableStateOf(existing?.imageKey ?: "strength")
  }
  var published by rememberSaveable(existing?.id) { mutableStateOf(existing?.published ?: true) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "New Workout Pack" else "Edit Workout Pack") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("pack_editor_title_input"),
        )
        OutlinedTextField(
          value = subtitle,
          onValueChange = { subtitle = it },
          label = { Text("Subtitle") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text("Category") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = difficulty,
            onValueChange = { difficulty = it },
            label = { Text("Level") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = priceDollars,
            onValueChange = { priceDollars = it },
            label = { Text("Price ($)") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = weeksText,
            onValueChange = { s -> weeksText = s.filter { it.isDigit() }.take(2) },
            label = { Text("Weeks") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Text(text = "Cover Artwork", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("strength" to "Strength", "conditioning" to "HIIT", "hero" to "Studio").forEach {
            (key, label) ->
            FilterChip(
              selected = imageKey == key,
              onClick = { imageKey = key },
              label = { Text(label) },
              shape = CircleShape,
            )
          }
        }
        OutlinedTextField(
          value = exercises,
          onValueChange = { exercises = it },
          label = { Text("Exercises (one per line)") },
          maxLines = 4,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Published to Store", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = published, onCheckedChange = { published = it })
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val priceCents = ((priceDollars.toDoubleOrNull() ?: 9.99) * 100).toLong()
          val weeks = (weeksText.toLongOrNull() ?: 6L).coerceIn(1L, 52L)
          onSave(title, subtitle, category, difficulty, weeks, priceCents, exercises, imageKey, published)
        },
        enabled = title.isNotBlank(),
        modifier = Modifier.testTag("save_pack_dialog_btn"),
      ) {
        Text("Save to Firestore")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutPlayerSheet(
  session: ActiveWorkoutSession,
  onTogglePause: () -> Unit,
  onNextExercise: () -> Unit,
  onFinishAndLog: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var sessionNote by rememberSaveable { mutableStateOf("") }
  val progress =
    if (session.exercises.isEmpty()) 1f
    else (session.currentIndex + 1).toFloat() / session.exercises.size.toFloat()
  val mins = session.elapsedSeconds / 60
  val secs = session.elapsedSeconds % 60

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "ACTIVE SESSION",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
          )
          Text(text = session.title, style = MaterialTheme.typography.headlineMedium)
        }
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Filled.Timer,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = String.format(Locale.US, "%02d:%02d", mins, secs),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }

      LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
      )

      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          Text(
            text = "Exercise ${session.currentIndex + 1} of ${session.exercises.size}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = session.exercises.getOrElse(session.currentIndex) { "Complete" },
            style = MaterialTheme.typography.headlineMedium,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        FilledTonalButton(
          onClick = onTogglePause,
          shape = CircleShape,
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(
            imageVector = if (session.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (session.isRunning) "Pause" else "Resume")
        }

        if (session.currentIndex + 1 < session.exercises.size) {
          Button(
            onClick = onNextExercise,
            shape = CircleShape,
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.SkipNext,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Next")
          }
        }
      }

      OutlinedTextField(
        value = sessionNote,
        onValueChange = { sessionNote = it },
        label = { Text("Session note (optional)") },
        placeholder = { Text("e.g., Increased squat weight by 5 lbs") },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      )

      Button(
        onClick = { onFinishAndLog(sessionNote) },
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("finish_log_workout_btn"),
      ) {
        Icon(
          imageVector = Icons.Filled.CheckCircle,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Complete & Log Session")
      }
    }
  }
}
