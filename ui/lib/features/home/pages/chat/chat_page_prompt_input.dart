part of 'chat_page.dart';

extension _ChatPagePromptInput on _ChatPageStateBase {
  bool get _canAcceptActivePromptInput =>
      _activeAcpAgentId == _kClawBotAcpAgentId &&
      _activeMode != ChatPageMode.openclaw &&
      _isAiResponding &&
      _editingUserMessageId == null &&
      !_hasPendingAgentUserInputRequest &&
      _activeRuntime?.activeAcpSessionId != null;

  Future<void> _submitActivePromptInput({
    bool steer = false,
    String? text,
  }) async {
    final runtime = _activeRuntime;
    final sessionId = runtime?.activeAcpSessionId;
    final agentId = _activeAcpAgentId;
    if (runtime == null || sessionId == null || agentId == null) return;
    final inputValue = _messageController.value;
    final submittedText = (text ?? inputValue.text).trim();
    final attachments = List<ChatInputAttachment>.of(_pendingAttachments);
    if (submittedText.isEmpty && attachments.isEmpty) return;
    if (steer && attachments.isNotEmpty) return;
    if (runtime.isSteeringInputPending) return;
    final targetGeneration = _conversationTargetRequestId;
    final draftMode = _modeState(_activeMode);
    final requestId = 'input-${DateTime.now().microsecondsSinceEpoch}';
    final queued = ChatQueuedPrompt(
      id: requestId,
      sessionId: sessionId,
      agentId: agentId,
      text: submittedText,
      attachments: attachments
          .map((item) => item.toMap())
          .toList(growable: false),
      conversationMode: activeConversationModeValue.storageValue,
      model: _activeMode == ChatPageMode.agent
          ? _activeAgentModelId
          : _activeDispatchSceneSelection?.modelId,
      effort: _activeMode == ChatPageMode.agent
          ? _activeAgentReasoningEffort
          : _activeConversationReasoningEffort,
      approvalPolicy: _agentPermissionMode.approvalPolicy,
      approvalsReviewer: _agentPermissionMode.approvalsReviewer,
      sandboxPolicy: _agentPermissionMode.sandboxPolicy,
      terminalEnvironment: _buildAgentTerminalEnvironmentPayload(),
    );
    try {
      final injected =
          steer &&
          await _runtimeCoordinator.steerActivePrompt(
            conversationId: runtime.conversationId,
            mode: runtime.mode,
            agentId: agentId,
            text: submittedText,
            requestId: requestId,
          );
      if (!injected) {
        await _runtimeCoordinator.enqueuePrompt(
          conversationId: runtime.conversationId,
          mode: runtime.mode,
          prompt: queued,
        );
      }
      // Keep edits made during steering admission, and never clear another
      // conversation's composer after the page has switched targets.
      if (!mounted || targetGeneration != _conversationTargetRequestId) return;
      setState(() {
        draftMode.consumeMessageAttachments(queued.attachments);
        if (_messageController.value == inputValue) {
          _messageController.clear();
          draftMode.draftMessage = '';
        }
      });
      if (steer && !injected) {
        showToast(
          'Follow-up queued.',
        );
      }
    } catch (error) {
      if (mounted && targetGeneration == _conversationTargetRequestId) {
        showToast(formatAgentRuntimeErrorForUser(error), type: ToastType.error);
      }
    }
  }

  Widget? _buildPendingPromptQueue() {
    final runtime = _activeRuntime;
    if (runtime == null) return null;
    final unconfirmed = runtime.isSteeringInputPending
        ? null
        : runtime.unconfirmedSteeringText;
    if (runtime.pendingPrompts.isEmpty && unconfirmed == null) return null;
    final palette = context.clawbotPalette;
    return Padding(
      key: const ValueKey('chat-prompt-queue'),
      padding: const EdgeInsets.fromLTRB(4, 0, 4, 4),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          if (unconfirmed != null) ...[
            Row(
              children: [
                Expanded(
                  child: Text(
                    'Follow-up awaiting confirmation',
                    style: TextStyle(
                      fontSize: 12,
                      color: palette.textSecondary,
                    ),
                  ),
                ),
                TextButton(
                  key: const ValueKey('chat-steering-receipt-dismiss'),
                  onPressed: () async {
                    try {
                      await _runtimeCoordinator.dismissUnconfirmedSteering(
                        conversationId: runtime.conversationId,
                        mode: runtime.mode,
                      );
                    } catch (error) {
                      if (mounted)
                        showToast(
                          formatAgentRuntimeErrorForUser(error),
                          type: ToastType.error,
                        );
                    }
                  },
                  child: Text('Reviewed'),
                ),
              ],
            ),
            Align(
              alignment: Alignment.centerLeft,
              child: Text(
                unconfirmed,
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(fontSize: 13, color: palette.textPrimary),
              ),
            ),
            Align(
              alignment: Alignment.centerLeft,
              child: Text(
                'Check the conversation before sending it again.',
                style: TextStyle(fontSize: 12, color: palette.textSecondary),
              ),
            ),
          ],
          if (runtime.pendingPrompts.isNotEmpty)
            Row(
              children: [
                Icon(
                  LucideIcons.listOrdered,
                  size: 14,
                  color: palette.textSecondary,
                ),
                const SizedBox(width: 6),
                Expanded(
                  child: Text(
                    runtime.promptQueuePaused
                        ? 'Queue paused'
                        : '${runtime.pendingPrompts.length} queued',
                    style: TextStyle(
                      fontSize: 12,
                      color: palette.textSecondary,
                    ),
                  ),
                ),
                if (runtime.promptQueuePaused && !runtime.hasInFlightTask)
                  TextButton(
                    key: const ValueKey('chat-prompt-queue-resume'),
                    onPressed: () => _runtimeCoordinator.resumePromptQueue(
                      conversationId: runtime.conversationId,
                      mode: runtime.mode,
                    ),
                    child: Text('Resume'),
                  ),
              ],
            ),
          ConstrainedBox(
            constraints: const BoxConstraints(maxHeight: 100),
            child: ListView.builder(
              padding: EdgeInsets.zero,
              shrinkWrap: true,
              itemCount: runtime.pendingPrompts.length,
              itemBuilder: (context, index) {
                final prompt = runtime.pendingPrompts[index];
                return Row(
                  key: ValueKey('queued-prompt-${prompt.id}'),
                  children: [
                    Expanded(
                      child: Text(
                        prompt.text.isNotEmpty
                            ? prompt.text
                            : 'Attachment',
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(
                          fontSize: 13,
                          color: palette.textPrimary,
                        ),
                      ),
                    ),
                    IconButton(
                      visualDensity: VisualDensity.compact,
                      tooltip: 'Remove from queue',
                      icon: const Icon(LucideIcons.x, size: 15),
                      onPressed: () => _runtimeCoordinator.removeQueuedPrompt(
                        conversationId: runtime.conversationId,
                        mode: runtime.mode,
                        promptId: prompt.id,
                      ),
                    ),
                  ],
                );
              },
            ),
          ),
        ],
      ),
    );
  }
}
