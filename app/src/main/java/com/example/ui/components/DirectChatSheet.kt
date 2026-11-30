package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CoachingMessage
import com.example.data.model.UserRole
import com.example.ui.FormeviaFitnessData
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DirectChatTarget(
  val coachId: String,
  val clientId: String,
  val partnerName: String,
  val partnerSubtitle: String,
  val partnerRoleLabel: String,
)

private sealed interface ChatListItem {
  val key: String

  data class DayHeader(override val key: String, val label: String) : ChatListItem
  data class MessageRow(override val key: String, val message: CoachingMessage) : ChatListItem
}

private data class InboxThreadItem(
  val target: DirectChatTarget,
  val messageCount: Int,
  val latestMessage: CoachingMessage?,
)

private fun formatMessageClock(timestamp: Timestamp?): String {
  if (timestamp == null) return "Sending…"
  return SimpleDateFormat("h:mm a", Locale.getDefault()).format(timestamp.toDate())
}

private fun formatMessageTime(timestamp: Timestamp?): String {
  if (timestamp == null) return "Sending…"
  return SimpleDateFormat("MMM d • h:mm a", Locale.getDefault()).format(timestamp.toDate())
}

private fun dayLabelForDate(date: Date): String {
  val msgCal = Calendar.getInstance().apply { time = date }
  val todayCal = Calendar.getInstance()
  val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
  return when {
    msgCal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
      msgCal.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR) -> "Today"
    msgCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
      msgCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
    else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectChatSheet(
  target: DirectChatTarget,
  currentUserId: String,
  messages: List<CoachingMessage>,
  onSendMessage: (String) -> Unit,
  onDismiss: () -> Unit,
  isCoachView: Boolean,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var draft by rememberSaveable(target.coachId, target.clientId) { mutableStateOf("") }
  val listState = rememberLazyListState()

  val threadMessages =
    remember(messages, target.coachId, target.clientId) {
      messages.filter { it.coachId == target.coachId && it.clientId == target.clientId }
    }

  val chatRows =
    remember(threadMessages) {
      buildList {
        var lastDay = ""
        threadMessages.forEach { msg ->
          val label = dayLabelForDate(msg.createdAt?.toDate() ?: Date())
          if (label != lastDay) {
            add(ChatListItem.DayHeader(key = "day_${label}_${msg.id}", label = label))
            lastDay = label
          }
          add(ChatListItem.MessageRow(key = "msg_${msg.id}", message = msg))
        }
      }
    }

  LaunchedEffect(chatRows.size, threadMessages.lastOrNull()?.id) {
    if (chatRows.isNotEmpty()) {
      listState.animateScrollToItem(chatRows.lastIndex)
    }
  }

  val starterPrompts =
    remember(isCoachView) {
      if (isCoachView) {
        listOf(
          "How did today's workout feel?",
          "Great consistency this week! Ready to progress?",
          "Let me know if any movement needs a form swap.",
        )
      } else {
        listOf(
          "Completed today's session — felt strong!",
          "Can we adjust my schedule for this week?",
          "Quick question about exercise form.",
        )
      }
    }

  val dispatchDraft: () -> Unit = {
    val text = draft.trim()
    if (text.isNotEmpty()) {
      onSendMessage(text)
      draft = ""
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 400.dp, max = 580.dp)
          .navigationBarsPadding()
          .imePadding()
          .testTag("direct_chat_sheet")
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = target.partnerName.take(2).uppercase().ifEmpty { "FV" },
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = target.partnerName,
              style = MaterialTheme.typography.titleLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
              Text(
                text = target.partnerRoleLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(7.dp),
            ) {}
            Text(
              text =
                if (target.partnerSubtitle.isNotBlank())
                  "Live • ${target.partnerSubtitle}"
                else "Live Firestore Sync",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.size(48.dp).testTag("close_chat_sheet_btn"),
        ) {
          Icon(imageVector = Icons.Filled.Close, contentDescription = "Close chat")
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Message History
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        if (threadMessages.isEmpty()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Spacer(modifier = Modifier.height(10.dp))
            Icon(
              imageVector = Icons.Filled.Forum,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(38.dp),
            )
            Text(
              text = "Start your conversation with ${target.partnerName}",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "Messages sync in real time between Client and Coach in Cloud Firestore.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              contentPadding = PaddingValues(top = 6.dp),
            ) {
              items(starterPrompts) { prompt ->
                SuggestionChip(
                  onClick = { onSendMessage(prompt) },
                  label = { Text(prompt, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
              }
            }
          }
        } else {
          LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().testTag("chat_message_list"),
          ) {
            items(chatRows, key = { it.key }) { item ->
              when (item) {
                is ChatListItem.DayHeader -> {
                  Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Surface(
                      shape = CircleShape,
                      color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                      Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                      )
                    }
                  }
                }
                is ChatListItem.MessageRow -> {
                  ChatBubble(
                    message = item.message,
                    isMine = item.message.senderId == currentUserId,
                  )
                }
              }
            }
          }
        }
      }

      if (threadMessages.isNotEmpty() && draft.isEmpty()) {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(starterPrompts) { prompt ->
            SuggestionChip(
              onClick = { onSendMessage(prompt) },
              label = { Text(prompt, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Composer
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = draft,
          onValueChange = { draft = it.take(600) },
          placeholder = { Text("Message ${target.partnerName}…") },
          maxLines = 3,
          shape = RoundedCornerShape(24.dp),
          keyboardOptions =
            KeyboardOptions(
              capitalization = KeyboardCapitalization.Sentences,
              imeAction = ImeAction.Send,
            ),
          keyboardActions = KeyboardActions(onSend = { dispatchDraft() }),
          modifier = Modifier.weight(1f).testTag("chat_message_input"),
        )
        FilledIconButton(
          onClick = dispatchDraft,
          enabled = draft.isNotBlank(),
          modifier = Modifier.size(48.dp).testTag("chat_send_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = "Send message",
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoachingInboxSheet(
  data: FormeviaFitnessData,
  onSelectTarget: (DirectChatTarget) -> Unit,
  onSelectCoachClick: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val threads =
    remember(data.effectiveRole, data.assignedClients, data.coachingMessages, data.profile, data.coaches) {
      when (data.effectiveRole) {
        UserRole.COACH -> {
          val msgsByClient = data.coachingMessages.groupBy { it.clientId }
          data.assignedClients
            .map { client ->
              val msgs = msgsByClient[client.userId].orEmpty()
              InboxThreadItem(
                target =
                  DirectChatTarget(
                    coachId = data.profile.userId,
                    clientId = client.userId,
                    partnerName = client.displayName.ifBlank { "Client" },
                    partnerSubtitle = "Goal: ${client.fitnessGoal.ifBlank { "General Fitness" }}",
                    partnerRoleLabel = "Client",
                  ),
                messageCount = msgs.size,
                latestMessage = msgs.lastOrNull(),
              )
            }
            .sortedByDescending { it.latestMessage?.createdAt?.seconds ?: 0L }
        }
        UserRole.ADMIN -> {
          data.coachingMessages
            .groupBy { it.threadId.ifBlank { "${it.coachId}_${it.clientId}" } }
            .values
            .mapNotNull { msgs ->
              val first = msgs.firstOrNull() ?: return@mapNotNull null
              val latest = msgs.lastOrNull()
              InboxThreadItem(
                target =
                  DirectChatTarget(
                    coachId = first.coachId,
                    clientId = first.clientId,
                    partnerName = latest?.senderName?.ifBlank { "Thread" } ?: "Coaching Thread",
                    partnerSubtitle = "Coach–Client Conversation",
                    partnerRoleLabel = "Thread",
                  ),
                messageCount = msgs.size,
                latestMessage = latest,
              )
            }
            .sortedByDescending { it.latestMessage?.createdAt?.seconds ?: 0L }
        }
        UserRole.CLIENT -> {
          if (data.profile.assignedCoachId.isBlank()) {
            emptyList()
          } else {
            val coachListing =
              data.coaches.firstOrNull { it.coachId == data.profile.assignedCoachId }
            val msgs =
              data.coachingMessages.filter {
                it.coachId == data.profile.assignedCoachId && it.clientId == data.profile.userId
              }
            listOf(
              InboxThreadItem(
                target =
                  DirectChatTarget(
                    coachId = data.profile.assignedCoachId,
                    clientId = data.profile.userId,
                    partnerName = data.profile.assignedCoachName.ifBlank { "Coach" },
                    partnerSubtitle = coachListing?.specialty ?: "Personal Coach",
                    partnerRoleLabel = "Coach",
                  ),
                messageCount = msgs.size,
                latestMessage = msgs.lastOrNull(),
              )
            )
          }
        }
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 280.dp, max = 520.dp)
          .navigationBarsPadding()
          .padding(horizontal = 18.dp)
          .padding(bottom = 24.dp)
          .testTag("coaching_inbox_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(text = "Coaching Messages", style = MaterialTheme.typography.headlineSmall)
          Text(
            text = "Real-time 1-on-1 threads powered by Cloud Firestore",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
          Icon(imageVector = Icons.Filled.Close, contentDescription = "Close messages inbox")
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      if (threads.isEmpty()) {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Groups,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(34.dp),
            )
            Text(
              text =
                when (data.effectiveRole) {
                  UserRole.CLIENT -> "No Coach Assigned Yet"
                  UserRole.COACH -> "No Assigned Clients Yet"
                  UserRole.ADMIN -> "No Active Chat Threads"
                },
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text =
                when (data.effectiveRole) {
                  UserRole.CLIENT ->
                    "Choose a certified Formevia Coach in the Coaching Hub to start real-time messaging."
                  UserRole.COACH ->
                    "Once athletes select you as their Coach, their direct chat threads appear here."
                  UserRole.ADMIN ->
                    "Coach–client messaging activity will appear here automatically."
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (data.effectiveRole == UserRole.CLIENT) {
              Button(
                onClick = {
                  onDismiss()
                  onSelectCoachClick()
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Text("Browse Coaches")
              }
            }
          }
        }
      } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(threads, key = { "${it.target.coachId}_${it.target.clientId}" }) { item ->
            Card(
              onClick = {
                onDismiss()
                onSelectTarget(item.target)
              },
              shape = MaterialTheme.shapes.large,
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier =
                Modifier.fillMaxWidth()
                  .testTag("inbox_thread_${item.target.coachId}_${item.target.clientId}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.primaryContainer,
                  modifier = Modifier.size(44.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = item.target.partnerName.take(2).uppercase().ifEmpty { "FV" },
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = item.target.partnerName,
                      style = MaterialTheme.typography.titleMedium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    if (item.latestMessage != null) {
                      Text(
                        text = formatMessageClock(item.latestMessage.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  Text(
                    text =
                      item.latestMessage?.let { "${it.senderName}: ${it.body}" }
                        ?: "No messages yet — tap to start chatting",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (item.messageCount > 0) {
                  Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                  ) {
                    Text(
                      text = item.messageCount.toString(),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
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

@Composable
private fun ChatBubble(message: CoachingMessage, isMine: Boolean) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
  ) {
    Surface(
      shape =
        if (isMine) RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
        else RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
      color =
        if (isMine) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
      border =
        if (isMine) null
        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.widthIn(max = 290.dp),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (!isMine) {
          Text(
            text = "${message.senderName} • ${message.senderRole.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Text(
          text = message.body,
          style = MaterialTheme.typography.bodyMedium,
          color =
            if (isMine) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = formatMessageClock(message.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color =
              if (isMine) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (isMine) {
            Icon(
              imageVector =
                if (message.createdAt == null) Icons.Filled.Schedule else Icons.Filled.DoneAll,
              contentDescription = if (message.createdAt == null) "Sending" else "Synced",
              tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
              modifier = Modifier.size(13.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
fun ClientCoachChatCard(
  assignedCoachId: String,
  assignedCoachName: String,
  coachSpecialty: String,
  threadMessages: List<CoachingMessage>,
  onOpenChat: () -> Unit,
  onSelectCoachClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val latest = threadMessages.lastOrNull()

  Card(
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().testTag("client_coach_chat_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Chat,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = "Coach Direct Chat", style = MaterialTheme.typography.titleLarge)
        }
        if (assignedCoachId.isNotBlank()) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Text(
              text = "${threadMessages.size} msgs",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }

      if (assignedCoachId.isBlank()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Groups,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "Choose a certified Formevia coach to start 1-on-1 direct messaging.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
          )
        }
        FilledTonalButton(
          onClick = onSelectCoachClick,
          shape = CircleShape,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("chat_pick_coach_btn"),
        ) {
          Text("Choose a Coach")
        }
      } else {
        Text(
          text =
            if (coachSpecialty.isNotBlank()) "Coach: $assignedCoachName • $coachSpecialty"
            else "Coach: $assignedCoachName",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.secondary,
        )
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            if (latest == null) {
              Text(
                text = "No messages yet. Say hello to $assignedCoachName or ask about your training plan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              Text(
                text = "${latest.senderName}: ${latest.body}",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = formatMessageTime(latest.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        Button(
          onClick = onOpenChat,
          shape = CircleShape,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_coach_chat_btn"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Chat,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Message $assignedCoachName")
        }
      }
    }
  }
}
