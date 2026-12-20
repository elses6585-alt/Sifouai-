package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.remote.configureAppCheck
import com.example.domain.model.AppSettings
import com.example.ui.chat.ChatScreen
import com.example.ui.chat.ChatViewModel
import com.example.ui.components.ProvideAppLocale
import com.example.ui.history.HistoryScreen
import com.example.ui.history.HistoryViewModel
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.SifoAITheme

private const val ROUTE_CHAT = "chat"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_SETTINGS = "settings"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge display and mount Compose root.
        enableEdgeToEdge()
        val sifoApp = application as SifoApplication
        val appContainer = sifoApp.container
        val lastCrash = sifoApp.consumeLastCrashSummary()

        setContent {
            val settings by appContainer.settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            var crashDialogText by remember { mutableStateOf(lastCrash) }

            ProvideAppLocale(language = settings.language) { isArabic ->
                SifoAITheme(
                    themeMode = settings.themeMode,
                    isArabic = isArabic,
                ) {
                    SifoAppNavHost(appContainer = appContainer)

                    crashDialogText?.let { summary ->
                        @Suppress("DEPRECATION")
                        val clipboard = LocalClipboardManager.current
                        AlertDialog(
                            onDismissRequest = {
                                sifoApp.clearLastCrashSummary()
                                crashDialogText = null
                            },
                            shape = RoundedCornerShape(22.dp),
                            title = { Text("Previous crash report") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "sifo AI closed unexpectedly on its last run. Share this technical detail to fix it quickly:",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        text = summary,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                    )
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        sifoApp.clearLastCrashSummary()
                                        crashDialogText = null
                                    }
                                ) {
                                    Text("Dismiss")
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(summary))
                                        sifoApp.clearLastCrashSummary()
                                        crashDialogText = null
                                    }
                                ) {
                                    Text("Copy & Close")
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SifoAppNavHost(appContainer: com.example.di.AppContainer) {
    val navController = rememberNavController()
    val chatViewModel: ChatViewModel = viewModel(
        factory = ChatViewModel.factory(
            manageConversations = appContainer.manageConversationsUseCase,
            streamChatReply = appContainer.streamChatReplyUseCase,
            settingsRepository = appContainer.settingsRepository,
        )
    )

    NavHost(
        navController = navController,
        startDestination = ROUTE_CHAT,
        enterTransition = { fadeIn() },
        exitTransition = { fadeOut() },
    ) {
        composable(ROUTE_CHAT) {
            val uiState by chatViewModel.uiState.collectAsStateWithLifecycle()
            val messages by chatViewModel.persistedMessages.collectAsStateWithLifecycle()
            val conversations by chatViewModel.conversations.collectAsStateWithLifecycle()

            ChatScreen(
                uiState = uiState,
                persistedMessages = messages,
                conversations = conversations,
                onInputChange = chatViewModel::onInputTextChanged,
                onSendMessage = chatViewModel::sendMessage,
                onStopGeneration = { chatViewModel.stopGeneration(persistPartial = true) },
                onRegenerate = chatViewModel::regenerateLastAssistantMessage,
                onRetry = chatViewModel::retryMessage,
                onNewChat = chatViewModel::startNewChat,
                onSelectConversation = chatViewModel::selectConversation,
                onRenameConversation = chatViewModel::renameConversation,
                onDeleteConversation = chatViewModel::deleteConversation,
                onSelectModel = chatViewModel::selectModel,
                onOpenHistory = { navController.navigate(ROUTE_HISTORY) },
                onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
            )
        }

        composable(ROUTE_HISTORY) {
            val historyViewModel: HistoryViewModel = viewModel(
                factory = HistoryViewModel.factory(appContainer.manageConversationsUseCase)
            )
            val uiState by historyViewModel.uiState.collectAsStateWithLifecycle()

            HistoryScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onSearchQueryChange = historyViewModel::onSearchQueryChanged,
                onOpenConversation = { id ->
                    chatViewModel.selectConversation(id)
                    navController.popBackStack()
                },
                onRenameConversation = historyViewModel::renameConversation,
                onDeleteConversation = historyViewModel::deleteConversation,
                onClearAll = historyViewModel::clearAllHistory,
            )
        }

        composable(ROUTE_SETTINGS) {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.factory(
                    settingsRepository = appContainer.settingsRepository,
                    manageConversations = appContainer.manageConversationsUseCase,
                )
            )
            val uiState by settingsViewModel.uiState.collectAsStateWithLifecycle()

            SettingsScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onSelectModel = settingsViewModel::setSelectedModel,
                onSelectTheme = settingsViewModel::setThemeMode,
                onSelectLanguage = settingsViewModel::setLanguage,
                onSaveCustomInstructions = settingsViewModel::setCustomInstructions,
                onClearAllHistory = settingsViewModel::clearAllHistory,
            )
        }
    }
}
