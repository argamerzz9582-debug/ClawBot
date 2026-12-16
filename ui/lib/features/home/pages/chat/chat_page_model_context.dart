part of 'chat_page.dart';

mixin _ChatPageModelContextMixin on _ChatPageStateBase {
  @override
  Future<void> _loadNormalChatModelContext() =>
      _loadNormalChatModelContextInternal();

  Future<void> _loadNormalChatModelContextInternal({
    bool refreshModels = false,
  }) async {
    try {
      final results = await Future.wait<dynamic>([
        refreshModels
            ? ModelProviderConfigService.refreshChatModelGroups()
            : ModelProviderConfigService.loadChatModelGroups(refresh: false),
        SceneModelConfigService.getSceneCatalog(),
      ]);
      if (!mounted) return;

      final groups = results[0] as List<ProviderModelGroup>;
      final catalog = results[1] as List<SceneCatalogItem>;
      final profiles = groups.map((group) => group.profile).toList();
      final modelOptionsByProfileId = <String, List<ProviderModelOption>>{
        for (final group in groups)
          group.profile.id: List<ProviderModelOption>.from(group.models),
      };

      setState(() {
        _sceneCatalog = catalog;
        _modelProviderProfiles = profiles;
        _modelOptionsByProfileId = _mergeChatModelOptions(
          profiles: profiles,
          source: modelOptionsByProfileId,
          sceneCatalog: catalog,
          overrideSelection: _activeConversationModelOverrideSelection,
        );
      });
      await _syncInvalidNormalConversationOverrideIfNeeded();
    } catch (e) {
      debugPrint('Loading the chat model context failure: $e');
    }
  }

  @override
  Future<void> _syncInvalidNormalConversationOverrideIfNeeded() async {
    if (_modelProviderProfiles.isEmpty) {
      return;
    }
    final configuredProfileIds = _modelProviderProfiles
        .where((item) => item.configured)
        .map((item) => item.id)
        .toSet();
    bool hasVerifiedModel(_ChatModelOverrideSelection? selection) {
      if (selection == null ||
          !configuredProfileIds.contains(selection.providerProfileId)) {
        return false;
      }
      return true; // A catalog response cannot invalidate user configuration.
    }

    final persisted = _conversationModelOverride;
    final pending = _pendingConversationModelOverride;
    final shouldClearPersisted =
        persisted != null &&
        !hasVerifiedModel(
          _ChatModelOverrideSelection(
            providerProfileId: persisted.providerProfileId,
            modelId: persisted.modelId,
          ),
        );
    final shouldClearPending = pending != null && !hasVerifiedModel(pending);

    if (!shouldClearPersisted && !shouldClearPending) {
      return;
    }

    final normalConversationId = _modeState(ChatPageMode.normal)
        .currentConversationId;
    if (shouldClearPersisted && normalConversationId != null) {
      await ConversationModelOverrideService.clearOverride(
        normalConversationId,
      );
    }
    if (!mounted) {
      return;
    }
    setState(() {
      if (shouldClearPersisted) {
        _conversationModelOverride = null;
      }
      if (shouldClearPending) {
        _pendingConversationModelOverride = null;
      }
      if (_conversationModelOverride == null &&
          _pendingConversationModelOverride == null) {
        _showConversationModelMentionChip = false;
      }
      _modelOptionsByProfileId = _mergeChatModelOptions(
        profiles: _modelProviderProfiles,
        source: _modelOptionsByProfileId,
        sceneCatalog: _sceneCatalog,
        overrideSelection: _activeConversationModelOverrideSelection,
      );
    });
  }

  @override
  Future<void> _loadConversationModelOverrideForNormalConversation(
    int? conversationId,
  ) async {
    if (conversationId == null) {
      if (!mounted) return;
      setState(() {
        _conversationModelOverride = null;
        _conversationReasoningEffort = null;
        if (_pendingConversationModelOverride == null) {
          _showConversationModelMentionChip = false;
        }
      });
      return;
    }
    final results = await Future.wait<dynamic>([
      ConversationModelOverrideService.getOverride(conversationId),
      ConversationReasoningEffortService.getEffort(conversationId),
    ]);
    final override = results[0] as ConversationModelOverride?;
    final reasoningEffort = results[1] as String?;
    if (!mounted) return;
    final nextSelection = override == null
        ? _pendingConversationModelOverride
        : _ChatModelOverrideSelection(
            providerProfileId: override.providerProfileId,
            modelId: override.modelId,
          );
    setState(() {
      _conversationModelOverride = override;
      _conversationReasoningEffort = reasoningEffort;
      _pendingConversationModelOverride = null;
      _pendingConversationReasoningEffort = null;
      _showConversationModelMentionChip = override != null;
      _modelOptionsByProfileId = _mergeChatModelOptions(
        profiles: _modelProviderProfiles,
        source: _modelOptionsByProfileId,
        sceneCatalog: _sceneCatalog,
        overrideSelection: nextSelection,
      );
    });
    await _syncInvalidNormalConversationOverrideIfNeeded();
  }

  @override
  Future<void> _persistPendingConversationModelOverrideIfNeeded(
    int conversationId,
  ) async {
    final pending = _pendingConversationModelOverride;
    final pendingReasoningEffort = _pendingConversationReasoningEffort;
    if (pending == null && pendingReasoningEffort == null) {
      return;
    }

    ConversationModelOverride? value;
    if (pending != null) {
      value = ConversationModelOverride(
        conversationId: conversationId,
        providerProfileId: pending.providerProfileId,
        modelId: pending.modelId,
      );
      await ConversationModelOverrideService.saveOverride(value);
    }
    final normalizedEffort = _normalizeReasoningEffort(pendingReasoningEffort);
    if (normalizedEffort != null) {
      await ConversationReasoningEffortService.saveEffort(
        conversationId,
        normalizedEffort,
      );
    }
    if (!mounted) return;
    final nextSelection = value == null
        ? _activeConversationModelOverrideSelection
        : _ChatModelOverrideSelection(
            providerProfileId: value.providerProfileId,
            modelId: value.modelId,
          );
    setState(() {
      if (value != null) {
        _conversationModelOverride = value;
      }
      _conversationReasoningEffort =
          normalizedEffort ?? _conversationReasoningEffort;
      _pendingConversationModelOverride = null;
      _pendingConversationReasoningEffort = null;
      _modelOptionsByProfileId = _mergeChatModelOptions(
        profiles: _modelProviderProfiles,
        source: _modelOptionsByProfileId,
        sceneCatalog: _sceneCatalog,
        overrideSelection: nextSelection,
      );
    });
  }

  @override
  void _removeActiveModelMentionTokenFromInput() {
    final token = _activeModelMentionToken;
    if (token == null) {
      return;
    }
    final value = _messageController.value;
    final text = value.text;
    final start = token.start.clamp(0, text.length);
    final end = token.end.clamp(start, text.length);
    final before = text.substring(0, start);
    final after = text.substring(end);
    var nextText = '$before$after';
    if (before.endsWith(' ') && after.startsWith(' ')) {
      nextText = '$before${after.substring(1)}';
    }
    if (nextText.startsWith(' ')) {
      nextText = nextText.substring(1);
    }
    final nextOffset = start > nextText.length ? nextText.length : start;
    _messageController.value = TextEditingValue(
      text: nextText,
      selection: TextSelection.collapsed(offset: nextOffset),
    );
  }

  @override
  Future<void> _applyConversationModelOverride({
    required String providerProfileId,
    required String modelId,
    bool displayAsMentionChip = false,
  }) async {
    _removeActiveModelMentionTokenFromInput();
    final selection = _ChatModelOverrideSelection(
      providerProfileId: providerProfileId,
      modelId: modelId,
    );
    final normalConversationId = _modeState(ChatPageMode.normal)
        .currentConversationId;

    if (normalConversationId == null) {
      if (!mounted) return;
      setState(() {
        _pendingConversationModelOverride = selection;
        _conversationModelOverride = null;
        _showConversationModelMentionChip = displayAsMentionChip;
        _showModelMentionPanel = false;
        _activeModelMentionToken = null;
        _modelOptionsByProfileId = _mergeChatModelOptions(
          profiles: _modelProviderProfiles,
          source: _modelOptionsByProfileId,
          sceneCatalog: _sceneCatalog,
          overrideSelection: selection,
        );
      });
    } else {
      final value = ConversationModelOverride(
        conversationId: normalConversationId,
        providerProfileId: providerProfileId,
        modelId: modelId,
      );
      await ConversationModelOverrideService.saveOverride(value);
      if (!mounted) return;
      setState(() {
        _conversationModelOverride = value;
        _pendingConversationModelOverride = null;
        _showConversationModelMentionChip = displayAsMentionChip;
        _showModelMentionPanel = false;
        _activeModelMentionToken = null;
        _modelOptionsByProfileId = _mergeChatModelOptions(
          profiles: _modelProviderProfiles,
          source: _modelOptionsByProfileId,
          sceneCatalog: _sceneCatalog,
          overrideSelection: selection,
        );
      });
    }

    final switchedLabel = displayAsMentionChip ? '@$modelId' : modelId;
    showToast(
      LegacyTextLocalizer.localize('Switched to $switchedLabel'),
      type: ToastType.success,
    );
  }

  @override
  Future<void> _applyConversationReasoningEffort(String reasoningEffort) async {
    final normalizedEffort = _normalizeReasoningEffort(reasoningEffort);
    if (normalizedEffort == null || _activeMode != ChatPageMode.normal) {
      return;
    }
    final normalConversationId = _modeState(ChatPageMode.normal)
        .currentConversationId;
    if (normalConversationId == null) {
      if (!mounted) return;
      setState(() {
        _pendingConversationReasoningEffort = normalizedEffort;
        _conversationReasoningEffort = null;
      });
    } else {
      await ConversationReasoningEffortService.saveEffort(
        normalConversationId,
        normalizedEffort,
      );
      if (!mounted) return;
      setState(() {
        _conversationReasoningEffort = normalizedEffort;
        _pendingConversationReasoningEffort = null;
      });
    }
    showToast(
      LegacyTextLocalizer.localize(
        normalizedEffort == 'none' ? 'Thinking disabled' : 'Reasoning effort set to $normalizedEffort',
      ),
      type: ToastType.success,
    );
  }

  @override
  Future<void> _clearConversationModelOverride() async {
    final hasOverride = _activeConversationModelOverrideSelection != null;
    if (!hasOverride) {
      return;
    }
    final normalConversationId = _modeState(ChatPageMode.normal)
        .currentConversationId;
    if (normalConversationId != null) {
      await ConversationModelOverrideService.clearOverride(
        normalConversationId,
      );
    }
    if (!mounted) return;
    setState(() {
      _conversationModelOverride = null;
      _pendingConversationModelOverride = null;
      _showConversationModelMentionChip = false;
      _modelOptionsByProfileId = _mergeChatModelOptions(
        profiles: _modelProviderProfiles,
        source: _modelOptionsByProfileId,
        sceneCatalog: _sceneCatalog,
        overrideSelection: null,
      );
    });
    showToast(
      LegacyTextLocalizer.localize('Restored scene default model'),
      type: ToastType.success,
    );
  }

  @override
  Map<String, dynamic>? _buildAgentModelOverridePayload() {
    return _buildChatModelOverridePayload();
  }

  @override
  Map<String, dynamic>? _buildChatModelOverridePayload() {
    if (_activeConversationMode != ChatPageMode.normal ||
        !_showConversationModelMentionChip) {
      return null;
    }
    final override = _activeConversationModelOverrideSelection;
    if (override == null) {
      return null;
    }
    ModelProviderProfileSummary? profile;
    for (final item in _modelProviderProfiles) {
      if (item.id == override.providerProfileId) {
        profile = item;
        break;
      }
    }
    ProviderModelOption? selectedModel;
    for (final item
        in _modelOptionsByProfileId[override.providerProfileId] ??
            const <ProviderModelOption>[]) {
      if (item.id == override.modelId) {
        selectedModel = item;
        break;
      }
    }
    if (selectedModel == null) {
      return null;
    }
    return {
      'providerProfileId': override.providerProfileId,
      'modelId': override.modelId,
      if ((selectedModel?.contextLimit ?? 0) > 0)
        'contextLimit': selectedModel!.contextLimit,
      if (profile != null && profile.baseUrl.trim().isNotEmpty)
        'apiBase': profile.baseUrl.trim(),
      if (profile != null && profile.protocolType.trim().isNotEmpty)
        'protocolType': profile.protocolType.trim(),
    };
  }

  @override
  _ActiveModelMentionToken? _parseActiveModelMentionToken(
    TextEditingValue value,
  ) {
    if (_activeConversationMode != ChatPageMode.normal || _isOpenClawSurface) {
      return null;
    }
    final selectionEnd = value.selection.baseOffset;
    final text = value.text;
    if (selectionEnd < 0 || selectionEnd > text.length) {
      return null;
    }

    var tokenStart = selectionEnd;
    while (tokenStart > 0) {
      final char = text.substring(tokenStart - 1, tokenStart);
      if (RegExp(r'\s').hasMatch(char)) {
        break;
      }
      tokenStart -= 1;
    }

    if (tokenStart >= text.length ||
        text.substring(tokenStart, tokenStart + 1) != '@') {
      return null;
    }
    if (tokenStart > 0) {
      final previousChar = text.substring(tokenStart - 1, tokenStart);
      if (!RegExp(r'\s').hasMatch(previousChar)) {
        return null;
      }
    }

    final query = text.substring(tokenStart + 1, selectionEnd);
    if (query.contains(RegExp(r'\s'))) {
      return null;
    }
    return _ActiveModelMentionToken(
      query: query,
      start: tokenStart,
      end: selectionEnd,
    );
  }

  @override
  Future<void> _openConversationModelSelector(
    BuildContext anchorContext,
  ) async {
    if (_conversationModelSelectorHandle != null ||
        !_conversationModelSelectorOpeningGuard.tryBegin()) {
      // Already open or waiting for the directory to refresh, not reopen.
      return;
    }
    final targetGeneration = _conversationTargetRequestId;
    try {
      if (_showSlashCommandPanel ||
          _showModelMentionPanel ||
          _openClawPanelExpanded) {
        setState(() {
          _showSlashCommandPanel = false;
          _showModelMentionPanel = false;
          _openClawPanelExpanded = false;
        });
      }
      if (!mounted || !anchorContext.mounted) {
        return;
      }
      // The key: can't adjust `_inputFocusNode.unfocus()` Nor can it be used. `showGlassPopup`
      // (push Navigator route).Both paths will make TextField out of focus → Soft keyboard collapse
      // The input bar sinks → popup anchor misalignment (the anchor is popup pop-up moment press the button on the screen position,
      // The button position has changed after the keyboard collapses).
      //
      // Flutter framework detail (important): `Route.requestFocus = false` **Can't** block push
      // The focus of the migration - `ModalRoute.didPush` is checked in `navigator.widget.requestFocus`
      // (Navigator's requestFocus) is not Route's. See also routes.dart:1668. To be thorough.
      // Skip this focus migration path, the only clean way is not to go the Navigator route - hang directly to Overlay.
      // Go here. [showOverlayGlassPopup], It takes OverlayEntry + Material + tap-outside +
      // BackButtonListener + DismissOverlayOnKeyboardHide + playReverse Cleanup time
      // Everything is packed.
      final anchorBox = findActiveRenderObject(anchorContext) as RenderBox?;
      final anchorRect = glassPopupAnchorFromContext(anchorContext);
      if (anchorBox == null || !anchorBox.hasSize || anchorRect == null) {
        return;
      }
      final popupWidth = math
          .max(260.0, anchorBox.size.width)
          .clamp(260.0, 320.0)
          .toDouble();
      const popupMaxHeight = 360.0;

      final currentSelection = _activeDispatchSceneSelection == null
          ? null
          : ConversationModelSelection(
              providerProfileId:
                  _activeDispatchSceneSelection!.providerProfileId,
              modelId: _activeDispatchSceneSelection!.modelId,
            );
      final handle = showOverlayGlassPopup<ConversationModelSelection>(
        context: context,
        sourceContext: anchorContext,
        anchor: anchorRect,
        builder: (handle) => ConversationModelSelectorContent(
          width: popupWidth,
          maxHeight: popupMaxHeight,
          loadLiveProviders: true,
          currentSelection: currentSelection,
          footer: ClawBotMenuItem(
            onTap: () async {
              await handle.dismiss();
              if (!mounted) return;
              await GoRouterManager.pushForResult<void>(
                '/home/model_provider_setting',
              );
              if (mounted) await _loadNormalChatModelContext();
            },
            leading: const Icon(Icons.settings_outlined),
            label: LegacyTextLocalizer.localize('Configure model connection'),
          ),
          // Soft keyboard "Determining" when submitting a search: first open the popup's "one-time keyboard hidden exemption", and then unfocus
          // In this way, the IME collapse will not be used as "users want to shut down popup" by DismissOverlayOnKeyboardHide.
          // Turn off the search results list by mistake and keep it.
          onSearchSubmitted: () {
            handle.keepOpenOnNextKeyboardHide();
            FocusManager.instance.primaryFocus?.unfocus();
          },
          // Restore the source before applying a selection that may rebuild it.
          onSelect: (selection) => unawaited(handle.dismiss(selection)),
        ),
      );
      setState(() {
        _conversationModelSelectorHandle = handle;
      });

      try {
        final selected = await handle.future;
        await handle.closed;
        if (!mounted ||
            targetGeneration != _conversationTargetRequestId ||
            selected == null) {
          return;
        }
        await _applyDispatchSceneModelSelection(
          providerProfileId: selected.providerProfileId,
          modelId: selected.modelId,
        );
      } finally {
        if (_conversationModelSelectorHandle == handle) {
          if (mounted) {
            setState(() {
              _conversationModelSelectorHandle = null;
            });
          } else {
            _conversationModelSelectorHandle = null;
          }
        }
      }
    } finally {
      _conversationModelSelectorOpeningGuard.finish();
    }
  }

  @override
  Future<void> _applyDispatchSceneModelSelection({
    required String providerProfileId,
    required String modelId,
  }) async {
    const sceneId = 'scene.dispatch.model';
    final currentSelection = _activeDispatchSceneSelection;
    if (currentSelection != null &&
        currentSelection.providerProfileId == providerProfileId &&
        currentSelection.modelId == modelId) {
      return;
    }
    if (_activeMode == ChatPageMode.agent && _isAiResponding) {
      if (mounted) {
        showToast(
          LegacyTextLocalizer.localize('Wait for the current Agent task to complete before switching the model.'),
          type: ToastType.error,
        );
      }
      return;
    }
    final selectionSerial = ++_dispatchSceneModelSelectionSerial;
    final targetGeneration = _conversationTargetRequestId;
    final selectionMode = _activeMode;
    try {
      final sessionId = _activeAgentThreadId?.trim();
      final updateExistingSession =
          _activeMode == ChatPageMode.agent &&
          sessionId != null &&
          sessionId.isNotEmpty &&
          currentSelection?.providerProfileId == providerProfileId;
      if (updateExistingSession) {
        // Model changes within the same connection belong to the existing
        // ACP session. Disconnecting here invalidates an empty session before
        // its first prompt and leaves the composer holding that stale id.
        await AgentRuntimeService.setSessionConfigOption(
          sessionId: sessionId,
          conversationId: _currentConversationId,
          agentId: _activeAcpAgentId,
          configId: 'model',
          value: modelId,
        );
      }
      await SceneModelConfigService.saveSceneModelBinding(
        sceneId: sceneId,
        providerProfileId: providerProfileId,
        modelId: modelId,
      );
      if (!mounted ||
          selectionSerial != _dispatchSceneModelSelectionSerial ||
          targetGeneration != _conversationTargetRequestId)
        return;
      if (selectionMode == ChatPageMode.agent) {
        _activeAgentModelId = modelId;
      }
      await _loadNormalChatModelContext();
      if (_activeMode == ChatPageMode.agent) {
        await _loadAgentModelOptions(force: true);
      }
      if (!mounted || selectionSerial != _dispatchSceneModelSelectionSerial) {
        return;
      }
      showToast(
        LegacyTextLocalizer.localize('The Agent model has been switched to $modelId'),
        type: ToastType.success,
      );
    } catch (e) {
      if (!mounted || selectionSerial != _dispatchSceneModelSelectionSerial) {
        return;
      }
      showToast(
        LegacyTextLocalizer.localize('Update Agent Model Failure: $e'),
        type: ToastType.error,
      );
    }
  }

  @override
  Widget _buildModelMentionPanel() {
    return _ChatModelMentionPanel(
      profiles: _modelProviderProfiles,
      providerModelsByProfileId: _modelOptionsByProfileId,
      query: _activeModelMentionToken?.query ?? '',
      currentSelection: _activeConversationModelOverrideSelection,
      onSelect: (selection) {
        unawaited(
          _applyConversationModelOverride(
            providerProfileId: selection.providerProfileId,
            modelId: selection.modelId,
            displayAsMentionChip: true,
          ),
        );
      },
    );
  }
}

class _ActiveModelMentionToken {
  final String query;
  final int start;
  final int end;

  const _ActiveModelMentionToken({
    required this.query,
    required this.start,
    required this.end,
  });

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    return other is _ActiveModelMentionToken &&
        other.query == query &&
        other.start == start &&
        other.end == end;
  }

  @override
  int get hashCode => Object.hash(query, start, end);
}

class _ChatModelOverrideSelection {
  final String providerProfileId;
  final String modelId;

  const _ChatModelOverrideSelection({
    required this.providerProfileId,
    required this.modelId,
  });
}

class _ChatModelMentionPanel extends StatefulWidget {
  final List<ModelProviderProfileSummary> profiles;
  final Map<String, List<ProviderModelOption>> providerModelsByProfileId;
  final String query;
  final _ChatModelOverrideSelection? currentSelection;
  final ValueChanged<_ChatModelOverrideSelection> onSelect;

  const _ChatModelMentionPanel({
    required this.profiles,
    required this.providerModelsByProfileId,
    required this.query,
    required this.currentSelection,
    required this.onSelect,
  });

  @override
  State<_ChatModelMentionPanel> createState() => _ChatModelMentionPanelState();
}

class _ChatModelMentionPanelState extends State<_ChatModelMentionPanel> {
  List<ProviderModelOption> _filteredModels(String profileId) {
    final normalizedQuery = widget.query.trim().toLowerCase();
    final models =
        widget.providerModelsByProfileId[profileId] ??
        const <ProviderModelOption>[];
    if (normalizedQuery.isEmpty) {
      return models;
    }
    return models.where((item) {
      final modelId = item.id.toLowerCase();
      final displayName = item.displayName.toLowerCase();
      return modelId.contains(normalizedQuery) ||
          displayName.contains(normalizedQuery);
    }).toList();
  }

  Widget _buildProviderHeader(
    ModelProviderProfileSummary profile,
    int modelCount,
  ) {
    final isCurrentProvider =
        widget.currentSelection?.providerProfileId == profile.id;
    final palette = context.clawbotPalette;
    return Padding(
      padding: const EdgeInsets.fromLTRB(10, 2, 10, 2),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
        decoration: BoxDecoration(
          color: isCurrentProvider
              ? palette.surfaceSecondary
              : Colors.transparent,
          borderRadius: BorderRadius.circular(12),
        ),
        child: Row(
          children: [
            Expanded(
              child: Text(
                profile.name,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(
                  fontSize: 12,
                  color: palette.textSecondary,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ),
            Text(
              '$modelCount',
              style: TextStyle(
                fontSize: 11,
                color: palette.textTertiary,
                fontWeight: FontWeight.w600,
              ),
            ),
            if (isCurrentProvider) ...[
              const SizedBox(width: 6),
              Icon(
                Icons.check_circle_rounded,
                size: 13,
                color: palette.accentPrimary,
              ),
            ],
          ],
        ),
      ),
    );
  }

  Widget _buildModelRow({
    required ModelProviderProfileSummary profile,
    required ProviderModelOption item,
  }) {
    final selected =
        widget.currentSelection?.providerProfileId == profile.id &&
        widget.currentSelection?.modelId == item.id;
    final palette = context.clawbotPalette;
    return Padding(
      padding: const EdgeInsets.fromLTRB(10, 2, 10, 2),
      child: buildConversationModelIdTooltip(
        modelId: item.id,
        child: InkWell(
          onTap: () {
            widget.onSelect(
              _ChatModelOverrideSelection(
                providerProfileId: profile.id,
                modelId: item.id,
              ),
            );
          },
          borderRadius: BorderRadius.circular(12),
          child: Container(
            width: double.infinity,
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
            decoration: BoxDecoration(
              color: selected ? palette.surfaceSecondary : Colors.transparent,
              borderRadius: BorderRadius.circular(12),
            ),
            child: Row(
              children: [
                Expanded(
                  child: Text(
                    item.id,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(
                      fontSize: 13,
                      color: palette.textPrimary,
                      fontWeight: FontWeight.w500,
                    ),
                  ),
                ),
                if (selected)
                  Icon(
                    Icons.check_rounded,
                    size: 15,
                    color: palette.accentPrimary,
                  ),
              ],
            ),
          ),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final visibleProfiles = widget.profiles.where((profile) {
      if (!profile.configured) {
        return false;
      }
      return _filteredModels(profile.id).isNotEmpty;
    }).toList();

    if (visibleProfiles.isEmpty) {
      return const SizedBox.shrink();
    }

    final mediaQuery = MediaQuery.of(context);
    final dynamicMaxHeight =
        (mediaQuery.size.height - mediaQuery.viewInsets.bottom - 180)
            .clamp(150.0, 240.0)
            .toDouble();

    return ConstrainedBox(
      constraints: BoxConstraints(maxHeight: dynamicMaxHeight),
      child: Scrollbar(
        child: ListView.builder(
          padding: const EdgeInsets.only(bottom: 6),
          itemCount: visibleProfiles.length,
          itemBuilder: (context, index) {
            final profile = visibleProfiles[index];
            final models = _filteredModels(profile.id);
            return Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                _buildProviderHeader(profile, models.length),
                if (models.isEmpty)
                  Padding(
                    padding: EdgeInsets.fromLTRB(12, 4, 12, 8),
                    child: Text(
                      LegacyTextLocalizer.localize('No matching models'),
                      style: TextStyle(
                        fontSize: 12,
                        color: context.isDarkTheme
                            ? context.clawbotPalette.textTertiary
                            : const Color(0xFF94A3B8),
                        fontWeight: FontWeight.w500,
                      ),
                    ),
                  )
                else
                  Column(
                    mainAxisSize: MainAxisSize.min,
                    children: models
                        .map(
                          (item) =>
                              _buildModelRow(profile: profile, item: item),
                        )
                        .toList(),
                  ),
                if (index != visibleProfiles.length - 1)
                  const SizedBox(height: 4),
              ],
            );
          },
        ),
      ),
    );
  }
}

// DismissOverlayOnKeyboardHide has been extracted to lib/widgets/glass_popup.dart,
// Reuse the context-usage tooltip in chat_input_area.dart.
// PR #410 introduced shouldDismissOnKeyboardHide One-time exemption + bottomInset<=0 reset
// Repairs have also moved there; the caller passes [OverlayGlassPopupHandle.keepOpenOnNextKeyboardHide]
// Trigger exemption (onSearchSubmitted for this file _openConversationModelSelector).
