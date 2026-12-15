import 'package:flutter/material.dart';

import '../../../../../models/conversation_model.dart';
import '../../../../../models/conversation_thread_target.dart';
import '../../../../../models/chat_message_model.dart';
import '../../../../../services/conversation_service.dart';
import '../../../../../services/conversation_history_service.dart';
import '../utils/deep_thinking_persistence.dart';

/// Dialogue Management Mixin
/// Responsible for the creation, loading, saving, switching and other functions of the dialogue
mixin ConversationManager<T extends StatefulWidget> on State<T> {
  bool _hasSavedConversation = false;

  Future<void> _persistDeepThinkingCardsForConversation(
    int conversationId,
    List<ChatMessageModel> snapshotMessages,
    ConversationMode mode,
  ) async {
    final candidates = snapshotMessages.where((message) {
      final cardData = message.cardData;
      return message.type == 2 &&
          cardData?['type'] == 'deep_thinking' &&
          !message.isHistoryPayloadOffloaded;
    });
    for (final message in candidates) {
      final cardData = message.cardData;
      if (cardData == null) continue;
      await ConversationHistoryService.upsertConversationUiCard(
        conversationId,
        entryId: message.id,
        cardData: buildPersistentDeepThinkingCardData(
          Map<String, dynamic>.from(cardData),
        ),
        createdAtMillis: message.createAt.millisecondsSinceEpoch,
        mode: mode,
      );
    }
  }

  // ===================== Abstract properties/methods (required in the main class) =====================

  List<ChatMessageModel> get messages;
  int? get currentConversationId;
  set currentConversationId(int? value);
  ConversationModel? get currentConversation;
  set currentConversation(ConversationModel? value);
  ConversationThreadTarget? get routeThreadTarget;
  ConversationMode get activeConversationModeValue;
  String? get agentIdForNewConversation => null;
  bool get hasMoreMessages;
  set hasMoreMessages(bool value);
  bool get isLoadingMore;
  set isLoadingMore(bool value);
  int get messageOffset;
  set messageOffset(int value);
  int captureConversationLifecycleToken();
  bool isConversationLifecycleTokenCurrent(int token);
  void invalidateConversationLifecycle();
  List<ChatMessageModel>? getInMemoryMessagesForConversation(
    int conversationId,
    ConversationMode mode,
  );
  ConversationModel? getInMemoryConversationForConversation(
    int conversationId,
    ConversationMode mode,
  );
  ({bool hasMore, int nextOffset})? getInMemoryHistoryPageForConversation(
    int conversationId,
    ConversationMode mode,
  ) => null;
  int getHistoryPageRevisionForConversation(
    int conversationId,
    ConversationMode mode,
  ) => 0;
  void onConversationHistoryPageLoaded(
    ConversationMode mode,
    int conversationId, {
    required bool hasMore,
    required int nextOffset,
  }) {}
  void onConversationReset(ConversationMode mode) {}
  void onConversationLoaded(
    ConversationMode mode,
    int conversationId,
    ConversationModel? conversation,
    List<ChatMessageModel> messages,
  ) {}
  void onConversationMissing(ConversationMode mode, int conversationId) {}
  void onConversationPersisted(
    ConversationMode mode,
    int conversationId,
    ConversationModel conversation,
    List<ChatMessageModel> messages,
  ) {}
  bool isEphemeralConversation(int conversationId, ConversationMode mode) =>
      false;

  bool _isConversationOperationCurrent(int token) =>
      mounted && isConversationLifecycleTokenCurrent(token);

  // ===================== conversation initialization =====================

  /// Initialization of the conversation
  Future<void> initializeConversation({int? lifecycleToken}) async {
    final token = lifecycleToken ?? captureConversationLifecycleToken();
    if (!_isConversationOperationCurrent(token)) {
      return;
    }
    final target = routeThreadTarget;
    final operationMode = target?.mode ?? activeConversationModeValue;

    // Multi-engine/cross-isolated scenarios, refresh the cache only when the native route carries conversationId
    if (target?.fromNativeRoute == true) {
      await ConversationHistoryService.reloadLocalCache();
      if (!_isConversationOperationCurrent(token)) {
        return;
      }
    }

    if (target != null) {
      if (target.isNewConversation) {
        await ConversationService.setCurrentConversationTarget(target);
        await ConversationHistoryService.saveCurrentConversationTarget(
          target,
          mode: target.mode,
        );
        if (!_isConversationOperationCurrent(token)) {
          return;
        }
        setState(() {
          messages.clear();
          currentConversationId = null;
          currentConversation = null;
          _hasSavedConversation = false;
          hasMoreMessages = false;
          messageOffset = 0;
          isLoadingMore = false;
        });
        onConversationReset(target.mode);
        return;
      }

      final conversationId = target.conversationId;
      if (conversationId != null) {
        await loadConversation(
          conversationId,
          mode: target.mode,
          lifecycleToken: token,
        );
        if (!_isConversationOperationCurrent(token)) {
          return;
        }
        await ConversationService.setCurrentConversationTarget(target);
        if (!_isConversationOperationCurrent(token)) {
          return;
        }
        await ConversationHistoryService.saveCurrentConversationTarget(
          target,
          mode: target.mode,
        );
        if (!_isConversationOperationCurrent(token)) {
          return;
        }
        verifyConversationExists(lifecycleToken: token);
        return;
      }
    }

    // If you don't pass conversationId, try to restore the last conversation
    final savedTarget =
        await ConversationHistoryService.getCurrentConversationTarget(
          mode: operationMode,
        );
    if (!_isConversationOperationCurrent(token)) {
      return;
    }
    if (savedTarget != null) {
      if (savedTarget.isNewConversation || savedTarget.conversationId == null) {
        await ConversationService.setCurrentConversationTarget(savedTarget);
        await ConversationHistoryService.saveCurrentConversationTarget(
          savedTarget,
          mode: operationMode,
        );
        if (!_isConversationOperationCurrent(token)) {
          return;
        }
        setState(() {
          messages.clear();
          currentConversationId = null;
          currentConversation = null;
          _hasSavedConversation = false;
          hasMoreMessages = false;
          messageOffset = 0;
          isLoadingMore = false;
        });
        onConversationReset(activeConversationModeValue);
        return;
      }

      await loadConversation(
        savedTarget.conversationId!,
        mode: savedTarget.mode,
        lifecycleToken: token,
      );
      if (!_isConversationOperationCurrent(token)) {
        return;
      }
      await ConversationService.setCurrentConversationTarget(savedTarget);
      if (!_isConversationOperationCurrent(token)) {
        return;
      }
      await ConversationHistoryService.saveCurrentConversationTarget(
        savedTarget,
        mode: operationMode,
      );
      if (!_isConversationOperationCurrent(token)) {
        return;
      }

      // After the resumption of the dialogue, verify again whether the dialogue is still there
      verifyConversationExists(lifecycleToken: token);
      return;
    }

    await _restoreLatestConversationOrReset(lifecycleToken: token);
  }

  Future<void> _restoreLatestConversationOrReset({int? lifecycleToken}) async {
    final token = lifecycleToken ?? captureConversationLifecycleToken();
    final operationMode = activeConversationModeValue;
    try {
      final latestConversation =
          await ConversationService.getLatestConversation(mode: operationMode);
      if (!_isConversationOperationCurrent(token)) {
        return;
      }
      if (latestConversation != null) {
        await loadConversation(
          latestConversation.id,
          mode: latestConversation.mode,
          lifecycleToken: token,
        );
        if (!_isConversationOperationCurrent(token)) {
          return;
        }
        await ConversationService.setCurrentConversationId(
          latestConversation.id,
          mode: latestConversation.mode,
        );
        if (!_isConversationOperationCurrent(token)) {
          return;
        }
        await ConversationHistoryService.saveCurrentConversationId(
          latestConversation.id,
          mode: latestConversation.mode,
        );
        if (!_isConversationOperationCurrent(token)) {
          return;
        }
        verifyConversationExists(lifecycleToken: token);
        return;
      }
    } catch (e) {
      debugPrint('Recovery of recent dialogue failures: $e');
    }

    if (!_isConversationOperationCurrent(token)) {
      return;
    }

    if (mounted) {
      setState(() {
        messages.clear();
        currentConversationId = null;
        currentConversation = null;
        _hasSavedConversation = false;
        hasMoreMessages = false;
        messageOffset = 0;
        isLoadingMore = false;
      });
    } else {
      messages.clear();
      currentConversationId = null;
      currentConversation = null;
      _hasSavedConversation = false;
      hasMoreMessages = false;
      messageOffset = 0;
      isLoadingMore = false;
    }

    onConversationReset(activeConversationModeValue);
    final blankTarget = ConversationThreadTarget.newConversation(
      mode: operationMode,
    );
    await ConversationService.setCurrentConversationTarget(blankTarget);
    if (!_isConversationOperationCurrent(token)) {
      return;
    }
    await ConversationHistoryService.saveCurrentConversationTarget(
      blankTarget,
      mode: operationMode,
    );
  }

  /// Loading the dialogue
  Future<void> loadConversation(
    int conversationId, {
    ConversationMode? mode,
    bool preferInMemory = true,
    int? lifecycleToken,
  }) async {
    final token = lifecycleToken ?? captureConversationLifecycleToken();
    if (!_isConversationOperationCurrent(token)) {
      return;
    }
    final operationMode = mode ?? activeConversationModeValue;
    try {
      final conversations = await ConversationService.getAllConversations(
        includeArchived: true,
      );
      if (!_isConversationOperationCurrent(token)) {
        return;
      }
      // Metadata I/O may overlap ACP updates or completion. Read the owning
      // runtime after the await, never reinstall its pre-request snapshot.
      final inMemoryConversation = preferInMemory
          ? getInMemoryConversationForConversation(
              conversationId,
              operationMode,
            )
          : null;
      final inMemoryMessages = preferInMemory
          ? getInMemoryMessagesForConversation(conversationId, operationMode)
          : null;
      ConversationModel? conversation;
      try {
        conversation = conversations.firstWhere(
          (c) => c.id == conversationId && c.mode == operationMode,
        );
      } catch (_) {
        conversation = null;
      }
      // Na history must still be admitted by the native account-aware list.
      // A stale local cache cannot restore a conversation hidden after logout.
      if (conversation == null && inMemoryConversation?.agentId == 'na-cloud') {
        onConversationMissing(operationMode, conversationId);
        return;
      }
      final resolvedConversation = inMemoryConversation ?? conversation;

      if (resolvedConversation != null) {
        if (!_isConversationOperationCurrent(token)) {
          return;
        }
        setState(() {
          currentConversationId = resolvedConversation.id;
          currentConversation = resolvedConversation;
          _hasSavedConversation = false;
        });
      } else {
        if (!_isConversationOperationCurrent(token)) {
          return;
        }
        setState(() {
          currentConversationId = conversationId;
          currentConversation = null;
          _hasSavedConversation = false;
        });
      }

      List<ChatMessageModel> savedMessages;
      if (inMemoryMessages != null) {
        savedMessages = List<ChatMessageModel>.from(inMemoryMessages);
        final page = getInMemoryHistoryPageForConversation(
          conversationId,
          operationMode,
        );
        setState(() {
          hasMoreMessages =
              page?.hasMore ??
              !isEphemeralConversation(conversationId, operationMode);
          messageOffset = page?.nextOffset ?? 0;
          isLoadingMore = false;
          // getInMemoryMessagesForConversation copied these entries from the
          // active runtime itself. Reinstalling them would dispose every row
          // notifier and interrupt an AgentRunGroupMessage that is currently
          // animating from running to completed.
        });
      } else {
        final historyRevision = getHistoryPageRevisionForConversation(
          conversationId,
          operationMode,
        );
        final pagedResult =
            await ConversationHistoryService.getConversationMessagesPaged(
              conversationId,
              mode: operationMode,
              limit: 50,
              offset: 0,
              expectedMessageCount: resolvedConversation?.messageCount,
            );
        if (!_isConversationOperationCurrent(token)) {
          return;
        }
        if (historyRevision !=
            getHistoryPageRevisionForConversation(
              conversationId,
              operationMode,
            )) {
          return;
        }
        final latestRuntimeMessages = preferInMemory
            ? getInMemoryMessagesForConversation(conversationId, operationMode)
            : null;
        final latestPage = latestRuntimeMessages == null
            ? null
            : getInMemoryHistoryPageForConversation(
                conversationId,
                operationMode,
              );
        // A live runtime may be admitted while storage is being read. Keep its
        // current items and add missing historical identities; the existing
        // runtime callback below still owns projection and lifecycle state.
        final knownIds = latestRuntimeMessages
            ?.map((message) => message.id)
            .toSet();
        savedMessages = latestRuntimeMessages == null
            ? pagedResult.messages
            : <ChatMessageModel>[
                ...latestRuntimeMessages,
                ...pagedResult.messages.where(
                  (message) => knownIds!.add(message.id),
                ),
              ];
        setState(() {
          hasMoreMessages = latestPage?.hasMore ?? pagedResult.hasMore;
          messageOffset = latestPage?.nextOffset ?? pagedResult.nextOffset;
          isLoadingMore = false;
          // `messages` may be the shared runtime's live list. Deliver the
          // snapshot to onConversationLoaded below; its coordinator owns
          // reconciliation and must see the current items before any mutation.
        });
      }
      final selectedPage = (
        hasMore: hasMoreMessages,
        nextOffset: messageOffset,
      );
      onConversationLoaded(
        operationMode,
        conversationId,
        resolvedConversation,
        // `savedMessages` is the snapshot actually selected for this load.
        // When a live runtime already owns the conversation, the page-level
        // list may still be empty after a refresh/rebuild. Passing `messages`
        // here used to turn that transient empty list into an authoritative
        // runtime snapshot and could erase the visible session.
        List<ChatMessageModel>.from(savedMessages),
      );
      onConversationHistoryPageLoaded(
        operationMode,
        conversationId,
        hasMore: selectedPage.hasMore,
        nextOffset: selectedPage.nextOffset,
      );
    } catch (e) {
      debugPrint('Loading a Conversation Failed: $e');
    }
  }

  // ===================== pagination load more =====================

  //Loading more historical messages
  Future<void> loadMoreMessages({int? lifecycleToken}) async {
    final token = lifecycleToken ?? captureConversationLifecycleToken();
    if (isLoadingMore) return;
    if (!_isConversationOperationCurrent(token)) {
      return;
    }
    final operationMode = activeConversationModeValue;
    final conversationId = currentConversationId;
    if (conversationId == null) return;
    if (isEphemeralConversation(conversationId, operationMode)) return;
    final historyPage = getInMemoryHistoryPageForConversation(
      conversationId,
      operationMode,
    );
    if (!(historyPage?.hasMore ?? hasMoreMessages)) return;
    final offset = historyPage?.nextOffset ?? messageOffset;
    final revision = getHistoryPageRevisionForConversation(
      conversationId,
      operationMode,
    );

    setState(() {
      isLoadingMore = true;
    });

    try {
      final pagedResult =
          await ConversationHistoryService.getConversationMessagesPaged(
            conversationId,
            mode: operationMode,
            limit: 50,
            offset: offset,
            expectedMessageCount: currentConversation?.messageCount,
          );
      if (_isConversationOperationCurrent(token)) {
        if (revision !=
            getHistoryPageRevisionForConversation(
              conversationId,
              operationMode,
            )) {
          // A successful edit invalidated this query's storage snapshot. Its
          // returned items and cursor must not undo the edit or skip old rows.
          setState(() => isLoadingMore = false);
          return;
        }
        setState(() {
          // OFFSET pages can overlap after a new ACP item is committed. The
          // existing live item wins; only new history identities are appended.
          final knownIds = messages.map((message) => message.id).toSet();
          messages.addAll(
            pagedResult.messages.where((message) => knownIds.add(message.id)),
          );
          hasMoreMessages = pagedResult.hasMore;
          messageOffset = pagedResult.nextOffset;
          isLoadingMore = false;
        });
        onConversationHistoryPageLoaded(
          operationMode,
          conversationId,
          hasMore: pagedResult.hasMore,
          nextOffset: pagedResult.nextOffset,
        );
      }
    } catch (e) {
      debugPrint('Load more messages failed: $e');
      if (_isConversationOperationCurrent(token)) {
        setState(() {
          isLoadingMore = false;
        });
      }
    }
  }

  // ===================== Dialogue presence check =====================

  //Check if the current conversation exists and switch to a new one if it does not exist
  Future<void> checkConversationExists({int? lifecycleToken}) async {
    final token = lifecycleToken ?? captureConversationLifecycleToken();
    final operationMode = activeConversationModeValue;
    final activeConversationId = currentConversationId;
    if (activeConversationId == null) return;
    if (isEphemeralConversation(activeConversationId, operationMode)) return;

    try {
      final allConversations = await ConversationService.getAllConversations(
        includeArchived: true,
      );
      if (!_isConversationOperationCurrent(token)) {
        return;
      }
      final exists = allConversations.any(
        (conversation) =>
            conversation.id == activeConversationId &&
            conversation.mode == operationMode,
      );

      if (!exists) {
        final missingConversationId = activeConversationId;
        final restored = await _restoreConversationFromMessages(
          missingConversationId,
          mode: operationMode,
          lifecycleToken: token,
        );
        if (!_isConversationOperationCurrent(token)) {
          return;
        }
        if (restored) {
          debugPrint('The current conversation is not in the list and has been recovered from the message record: $currentConversationId');
          return;
        }
        invalidateConversationLifecycle();
        final transitionToken = captureConversationLifecycleToken();
        onConversationMissing(operationMode, missingConversationId);

        final sameModeConversations = allConversations
            .where((conversation) => conversation.mode == operationMode)
            .toList();
        if (sameModeConversations.isNotEmpty) {
          final fallbackConversation = sameModeConversations.first;
          await loadConversation(
            fallbackConversation.id,
            mode: fallbackConversation.mode,
            lifecycleToken: transitionToken,
          );
          if (!_isConversationOperationCurrent(transitionToken)) {
            return;
          }
          final fallbackTarget = ConversationThreadTarget.existing(
            conversationId: fallbackConversation.id,
            mode: fallbackConversation.mode,
          );
          await ConversationService.setCurrentConversationTarget(
            fallbackTarget,
          );
          if (!_isConversationOperationCurrent(transitionToken)) {
            return;
          }
          await ConversationHistoryService.saveCurrentConversationTarget(
            fallbackTarget,
            mode: fallbackConversation.mode,
          );
          debugPrint('The current dialogue has failed and has been switched to the most recent dialogue: ${fallbackConversation.id}');
          return;
        }

        if (_isConversationOperationCurrent(transitionToken)) {
          // The conversation has been removed, switch to a new conversation
          setState(() {
            messages.clear();
            currentConversationId = null;
            currentConversation = null;
            hasMoreMessages = false;
            messageOffset = 0;
            isLoadingMore = false;
          });
        } else {
          return;
        }
        onConversationReset(operationMode);
        final blankTarget = ConversationThreadTarget.newConversation(
          mode: operationMode,
        );
        await ConversationService.setCurrentConversationTarget(blankTarget);
        if (!_isConversationOperationCurrent(transitionToken)) {
          return;
        }
        await ConversationHistoryService.saveCurrentConversationTarget(
          blankTarget,
          mode: operationMode,
        );
        debugPrint('The current dialogue has been deleted and has been switched to a new conversation.');
      }
    } catch (e) {
      debugPrint('Check the dialogue for existential failure: $e');
    }
  }

  Future<bool> _restoreConversationFromMessages(
    int conversationId, {
    required ConversationMode mode,
    int? lifecycleToken,
  }) async {
    final token = lifecycleToken ?? captureConversationLifecycleToken();
    try {
      final historyRevision = getHistoryPageRevisionForConversation(
        conversationId,
        mode,
      );
      final page =
          await ConversationHistoryService.getConversationMessagesPaged(
            conversationId,
            mode: mode,
            limit: 50,
            offset: 0,
            expectedMessageCount: currentConversation?.messageCount,
          );
      if (!_isConversationOperationCurrent(token)) {
        return false;
      }
      if (historyRevision !=
          getHistoryPageRevisionForConversation(conversationId, mode)) {
        // An edited history is not proof of a missing conversation. Leave the
        // selected runtime and its reset cursor to the committed edit owner.
        return true;
      }
      final savedMessages = page.messages;
      if (savedMessages.isEmpty) {
        if (page.hasMore && messages.isEmpty) {
          setState(() {
            hasMoreMessages = true;
            messageOffset = page.nextOffset;
            isLoadingMore = false;
          });
          onConversationHistoryPageLoaded(
            mode,
            conversationId,
            hasMore: true,
            nextOffset: page.nextOffset,
          );
        }
        return page.hasMore;
      }

      final firstUserMessage = savedMessages.firstWhere(
        (m) => m.user == 1 && (m.text ?? '').isNotEmpty,
        orElse: () => ChatMessageModel.userMessage("The New Dialogue"),
      );
      final titleText = firstUserMessage.text ?? 'The New Dialogue';
      final title = titleText.length > 20
          ? '${titleText.substring(0, 20)}...'
          : titleText;

      final newest = savedMessages.isNotEmpty ? savedMessages.first : null;
      final oldest = savedMessages.isNotEmpty ? savedMessages.last : null;
      final lastText = newest?.text ?? '';
      final createdAt =
          oldest?.createAt.millisecondsSinceEpoch ??
          DateTime.now().millisecondsSinceEpoch;
      final updatedAt = newest?.createAt.millisecondsSinceEpoch ?? createdAt;

      final recovered = ConversationModel(
        id: conversationId,
        mode: mode,
        title: title,
        summary: currentConversation?.summary,
        status: currentConversation?.status ?? 0,
        lastMessage: lastText,
        messageCount: savedMessages.length,
        createdAt: createdAt,
        updatedAt: updatedAt,
      );

      // A bounded page does not describe the complete conversation count or
      // creation time. Never write those partial values over durable metadata.
      if (!page.hasMore) {
        await ConversationService.updateConversation(
          recovered,
          preserveLatestMetadata: true,
        );
      }
      if (!_isConversationOperationCurrent(token)) {
        return false;
      }
      final restoredTarget = ConversationThreadTarget.existing(
        conversationId: conversationId,
        mode: mode,
      );
      await ConversationService.setCurrentConversationTarget(restoredTarget);
      if (!_isConversationOperationCurrent(token)) {
        return false;
      }
      await ConversationHistoryService.saveCurrentConversationTarget(
        restoredTarget,
        mode: mode,
      );
      if (!_isConversationOperationCurrent(token)) {
        return false;
      }

      if (_isConversationOperationCurrent(token)) {
        final previousPage = getInMemoryHistoryPageForConversation(
          conversationId,
          mode,
        );
        setState(() {
          currentConversation = recovered;
          final knownIds = messages.map((message) => message.id).toSet();
          messages.addAll(
            savedMessages.where((message) => knownIds.add(message.id)),
          );
          hasMoreMessages = previousPage?.hasMore ?? page.hasMore;
          messageOffset = previousPage?.nextOffset ?? page.nextOffset;
          isLoadingMore = false;
        });
        final selectedPage = (
          hasMore: hasMoreMessages,
          nextOffset: messageOffset,
        );
        onConversationLoaded(
          mode,
          conversationId,
          recovered,
          List<ChatMessageModel>.from(messages),
        );
        onConversationHistoryPageLoaded(
          mode,
          conversationId,
          hasMore: selectedPage.hasMore,
          nextOffset: selectedPage.nextOffset,
        );
      }
      return true;
    } catch (e) {
      debugPrint('Recovery from message record conversation failure: $e');
      return false;
    }
  }

  //Verify whether the conversation exists (delayed execution, blocking initialization)
  void verifyConversationExists({int? lifecycleToken}) {
    final token = lifecycleToken ?? captureConversationLifecycleToken();
    // Delayed check to allow time for UI rendering
    Future.delayed(const Duration(milliseconds: 100), () async {
      if (!_isConversationOperationCurrent(token)) return;
      await checkConversationExists(lifecycleToken: token);
    });
  }

  /// Check and process deleted conversations (for drawer when closed)
  void checkAndHandleDeletedConversation({int? lifecycleToken}) {
    final token = lifecycleToken ?? captureConversationLifecycleToken();
    if (currentConversationId == null) return;

    // Delay check to ensure that the drawer closes the animation and the routing navigation is complete
    Future.delayed(const Duration(milliseconds: 300), () async {
      if (!_isConversationOperationCurrent(token)) return;
      await checkConversationExists(lifecycleToken: token);
    });
  }

  // ===================== Conversation Save =====================

  /// Persistence conversation snapshots
  Future<void> persistConversationSnapshot({
    bool markComplete = false,
    int? lifecycleToken,
    bool rethrowOnFailure = false,
  }) async {
    if (messages.isEmpty) return;
    final token = lifecycleToken ?? captureConversationLifecycleToken();

    // Capture state immediately to prevent dirty readings caused by context switching during asynchronous operation
    final snapshotMessages = List<ChatMessageModel>.from(messages);
    final snapshotConversationId = currentConversationId;
    final snapshotConversation = currentConversation;
    final snapshotMode = activeConversationModeValue;
    final snapshotAgentId = snapshotMode == ConversationMode.openclaw
        ? null
        : snapshotConversation?.agentId ?? agentIdForNewConversation;
    if (snapshotConversationId != null &&
        isEphemeralConversation(snapshotConversationId, snapshotMode)) {
      return;
    }

    try {
      debugPrint("[conversation manager] Conversation persistence markComplete: $markComplete");
      final now = DateTime.now().millisecondsSinceEpoch;
      final lastMessage = snapshotMessages.isNotEmpty
          ? (snapshotMessages[0].text ?? '')
          : '';
      final messageCount = snapshotMessages.length;

      final firstUserMessage = snapshotMessages.firstWhere(
        (m) => m.user == 1,
        orElse: () => ChatMessageModel.userMessage("The New Dialogue"),
      );
      final userText = firstUserMessage.text ?? 'The New Dialogue';
      final title = userText.length > 20
          ? '${userText.substring(0, 20)}...'
          : userText;

      String? summary;

      int? targetId = snapshotConversationId;

      if (targetId == null) {
        final newConversationId = await ConversationService.createConversation(
          title: title,
          summary: summary,
          mode: snapshotMode,
          agentId: snapshotAgentId,
          rethrowOnError: rethrowOnFailure,
        );

        if (newConversationId != null) {
          targetId = newConversationId;

          if (_isConversationOperationCurrent(token) &&
              currentConversationId == snapshotConversationId) {
            setState(() {
              currentConversationId = newConversationId;
              currentConversation = ConversationModel(
                id: newConversationId,
                mode: snapshotMode,
                agentId: snapshotAgentId,
                title: title,
                summary: summary,
                status: 0,
                lastMessage: lastMessage,
                messageCount: messageCount,
                createdAt: now,
                updatedAt: now,
              );
            });
          }

          // After setState above, currentConversationId is now newConversationId.
          // Use targetId for subsequent guard checks so that service calls are
          // not accidentally skipped after a successful create.
          if (_isConversationOperationCurrent(token) &&
              currentConversationId == targetId) {
            await ConversationService.setCurrentConversationId(
              newConversationId,
              mode: snapshotMode,
            );
            await ConversationHistoryService.saveCurrentConversationId(
              newConversationId,
              mode: snapshotMode,
            );
          }
        }
      }

      if (targetId == null) {
        throw StateError('Conversation creation returned no id.');
      }

      if (targetId != null) {
        // Update the current conversation only if the current context is still the conversationID
        if (_isConversationOperationCurrent(token) &&
            currentConversationId == targetId) {
          await ConversationService.setCurrentConversationId(
            targetId,
            mode: snapshotMode,
          );
          await ConversationHistoryService.saveCurrentConversationId(
            targetId,
            mode: snapshotMode,
          );
        }

        final baseConversation =
            snapshotConversation ??
            ConversationModel(
              id: targetId,
              mode: snapshotMode,
              agentId: snapshotAgentId,
              title: title,
              summary: summary,
              status: 0,
              lastMessage: lastMessage,
              messageCount: messageCount,
              createdAt: now,
              updatedAt: now,
            );

        final updatedConversation = baseConversation.copyWith(
          summary: summary ?? baseConversation.summary,
          lastMessage: lastMessage,
          messageCount: messageCount,
          updatedAt: now,
        );

        await ConversationService.updateConversation(
          updatedConversation,
          preserveLatestMetadata: true,
        );

        await _persistDeepThinkingCardsForConversation(
          targetId,
          snapshotMessages,
          snapshotMode,
        );

        if (_isConversationOperationCurrent(token) &&
            currentConversationId == targetId) {
          setState(() {
            currentConversation = updatedConversation;
          });
        }

        if (_isConversationOperationCurrent(token)) {
          onConversationPersisted(
            snapshotMode,
            targetId,
            updatedConversation,
            List<ChatMessageModel>.from(snapshotMessages),
          );
        }

        if (markComplete) {
          await ConversationService.completeConversation(
            targetId,
            mode: snapshotMode,
          );
        }
      }
    } catch (e) {
      debugPrint('Save the conversation failure: $e');
      if (rethrowOnFailure) rethrow;
    }
  }

  /// Save existing conversation snapshots
  Future<void> saveExistingConversation() async {
    if (_hasSavedConversation) {
      await persistConversationSnapshot(markComplete: true);
    }
  }

  /// Preservation of dialogue
  Future<void> saveConversation() async {
    _hasSavedConversation = true;
    await persistConversationSnapshot(markComplete: true);
  }

  //Creating a new dialogue
  Future<void> createNewConversation() async {
    invalidateConversationLifecycle();
    final token = captureConversationLifecycleToken();
    if (!_isConversationOperationCurrent(token)) {
      return;
    }
    setState(() {
      messages.clear();
      currentConversationId = null;
      currentConversation = null;
      _hasSavedConversation = false;
      hasMoreMessages = false;
      messageOffset = 0;
      isLoadingMore = false;
    });
    onConversationReset(activeConversationModeValue);

    final blankTarget = ConversationThreadTarget.newConversation(
      mode: activeConversationModeValue,
    );
    await ConversationService.setCurrentConversationTarget(blankTarget);
    if (!_isConversationOperationCurrent(token)) {
      return;
    }
    await ConversationHistoryService.saveCurrentConversationTarget(
      blankTarget,
      mode: activeConversationModeValue,
    );
  }
}
