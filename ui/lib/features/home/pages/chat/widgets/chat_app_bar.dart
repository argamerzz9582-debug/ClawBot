part of 'chat_widgets.dart';

/// A presentation command. Its callback continues through the existing owner.
class ChatAppBarAction {
  const ChatAppBarAction({
    required this.label,
    required this.icon,
    required this.onSelected,
  });
  final String label;
  final IconData icon;
  final FutureOr<void> Function(BuildContext anchorContext) onSelected;
}

enum ChatSurfaceMode { workspace, normal, openclaw }

class ChatAcpAgentModeOption {
  const ChatAcpAgentModeOption({
    required this.id,
    required this.name,
    this.enabled = true,
    this.installed = true,
    this.status = 'online',
  });

  final String id;
  final String name;
  final bool enabled;
  final bool installed;
  final String status;

  bool get isAvailable =>
      enabled && installed && status.trim().toLowerCase() != 'missing';
}

/// Chat page AppBar
class ChatAppBar extends StatelessWidget {
  static const _navigationButtonSize = 40.0;

  final VoidCallback onMenuTap;
  final String? title;
  final List<ChatAppBarAction> actions;
  final Key? tutorialActionsAnchorKey;
  final VoidCallback? onPrimaryModeTap;
  final ChatSurfaceMode activeMode;
  final ValueChanged<ChatSurfaceMode> onModeChanged;
  final ChatIslandDisplayLayer displayLayer;
  final ValueChanged<ChatIslandDisplayLayer> onDisplayLayerChanged;
  final ValueChanged<BuildContext> onTerminalEnvironmentTap;
  final VoidCallback onTerminalTap;
  final VoidCallback onBrowserTap;
  final bool hasTerminalEnvironment;
  final bool isBrowserEnabled;
  final bool showTerminalActions;
  final String? activeToolType;
  final List<ChatAcpAgentModeOption> acpAgentModes;
  final String? activeAcpAgentId;
  final bool showAppUpdateIndicator;
  final VoidCallback? onAppUpdateTap;
  final String? appUpdateTooltip;
  final bool translucent;
  final AppBackgroundVisualProfile visualProfile;

  /// Keeps the spacious header in medium-width windows without side panes.
  final bool usePadLayout;
  final bool showMenuButton;
  final bool showSurfaceSwitcher;
  final bool isPureChatSelected;
  final bool showWorkspacePaneButton;
  final VoidCallback? onWorkspacePaneTap;
  final VoidCallback? onConversationPaneTap;
  final bool conversationPaneVisible;
  final bool workspacePaneVisible;
  final Key? tutorialMenuAnchorKey;
  final Key? tutorialModeAnchorKey;

  const ChatAppBar({
    super.key,
    required this.onMenuTap,
    this.title,
    this.actions = const [],
    this.tutorialActionsAnchorKey,
    this.onPrimaryModeTap,
    required this.activeMode,
    required this.onModeChanged,
    this.displayLayer = ChatIslandDisplayLayer.mode,
    required this.onDisplayLayerChanged,
    required this.onTerminalEnvironmentTap,
    required this.onTerminalTap,
    required this.onBrowserTap,
    this.hasTerminalEnvironment = false,
    this.isBrowserEnabled = false,
    this.showTerminalActions = true,
    this.activeToolType,
    this.acpAgentModes = const <ChatAcpAgentModeOption>[],
    this.activeAcpAgentId,
    this.showAppUpdateIndicator = false,
    this.onAppUpdateTap,
    this.appUpdateTooltip,
    this.translucent = false,
    this.visualProfile = AppBackgroundVisualProfile.defaultProfile,
    this.usePadLayout = false,
    this.showMenuButton = true,
    this.showSurfaceSwitcher = true,
    this.isPureChatSelected = false,
    this.showWorkspacePaneButton = false,
    this.onWorkspacePaneTap,
    this.onConversationPaneTap,
    this.conversationPaneVisible = false,
    this.workspacePaneVisible = false,
    this.tutorialMenuAnchorKey,
    this.tutorialModeAnchorKey,
  });

  String _modeLabel() {
    if (isPureChatSelected) return 'Pure chat';
    for (final agent in acpAgentModes) {
      if (agent.id == activeAcpAgentId) return agent.name;
    }
    final id = activeAcpAgentId?.trim();
    if (id == 'na-cloud') return 'Na';
    if (id == 'openclaw') return 'OpenClaw';
    if (id != null &&
        id.isNotEmpty &&
        AgentBrandIcon.normalizeAgentId(id) != 'clawbot-acp') {
      return id;
    }
    return 'ClawBot Agent';
  }

  Future<void> _openActionsMenu(BuildContext anchorContext) async {
    final items = <ChatAppBarAction>[
      ...actions,
      ChatAppBarAction(
        label: !showSurfaceSwitcher && onWorkspacePaneTap != null
            ? _workspacePaneLabel()
            : activeMode == ChatSurfaceMode.workspace
            ? 'Return to conversation'
            : 'Workspace files',
        icon: LucideIcons.folder,
        onSelected: (_) {
          if (!showSurfaceSwitcher && onWorkspacePaneTap != null) {
            onWorkspacePaneTap!();
          } else {
            onModeChanged(
              activeMode == ChatSurfaceMode.workspace
                  ? ChatSurfaceMode.normal
                  : ChatSurfaceMode.workspace,
            );
          }
        },
      ),
      if (showTerminalActions)
        ChatAppBarAction(
          label: 'Terminal',
          icon: LucideIcons.terminal,
          onSelected: (_) => onTerminalTap(),
        ),
      if (showTerminalActions)
        ChatAppBarAction(
          label: 'Environment variables',
          icon: LucideIcons.slidersHorizontal,
          onSelected: onTerminalEnvironmentTap,
        ),
      if (isBrowserEnabled)
        ChatAppBarAction(
          label: 'Browser',
          icon: LucideIcons.globe,
          onSelected: (_) => onBrowserTap(),
        ),
      if (onPrimaryModeTap != null)
        ChatAppBarAction(
          label: 'Agent sessions',
          icon: LucideIcons.messagesSquare,
          onSelected: (_) => onPrimaryModeTap!(),
        ),
      if (showAppUpdateIndicator && onAppUpdateTap != null)
        ChatAppBarAction(
          label: appUpdateTooltip ?? 'Check for updates',
          icon: LucideIcons.download,
          onSelected: (_) => onAppUpdateTap!(),
        ),
    ];
    final tapTarget = glassPopupAnchorFromContext(anchorContext);
    if (tapTarget == null) return;
    // Pad menus capture their shared capsule. Phone menus retain the visible
    // circle inside the padded touch target.
    final anchor = usePadLayout || onConversationPaneTap != null
        ? tapTarget
        : Rect.fromCenter(
            center: tapTarget.center,
            width: _navigationButtonSize,
            height: _navigationButtonSize,
          );
    final selected = await showClawBotMenu<int>(
      context: anchorContext,
      sourceContext: anchorContext,
      anchor: anchor,
      width: 260,
      requestFocus: usePadLayout || onConversationPaneTap != null,
      items: [
        for (var index = 0; index < items.length; index++)
          ClawBotPopupMenuItem<int>(
            value: index,
            child: Row(
              children: [
                Icon(items[index].icon, size: 20),
                const SizedBox(width: ClawBotMenuStyle.iconGap),
                Expanded(child: Text(items[index].label)),
              ],
            ),
          ),
      ],
    );
    if (selected != null && anchorContext.mounted) {
      await items[selected].onSelected(anchorContext);
    }
  }

  String _conversationPaneLabel() => conversationPaneVisible
      ? 'Hide conversations'
      : 'Show conversations';

  String _workspacePaneLabel() => workspacePaneVisible
      ? 'Hide workspace'
      : 'Show workspace';

  Future<void> _openLayoutMenu(BuildContext anchorContext) async {
    final tapTarget = glassPopupAnchorFromContext(anchorContext);
    if (tapTarget == null) return;
    final selected = await showClawBotMenu<int>(
      context: anchorContext,
      sourceContext: anchorContext,
      anchor: tapTarget,
      requestFocus: true,
      items: [
        if (onConversationPaneTap != null)
          ClawBotPopupMenuItem<int>(
            key: const ValueKey('chat-app-bar-layout-conversations'),
            value: 0,
            selected: conversationPaneVisible,
            child: _layoutMenuLabel(
              icon: LucideIcons.panelLeft,
              label: _conversationPaneLabel(),
              shortcut: 'Ctrl+B',
            ),
          ),
        if (showWorkspacePaneButton && onWorkspacePaneTap != null)
          ClawBotPopupMenuItem<int>(
            key: const ValueKey('chat-app-bar-layout-workspace'),
            value: 1,
            selected: workspacePaneVisible,
            child: _layoutMenuLabel(
              icon: LucideIcons.panelRight,
              label: _workspacePaneLabel(),
              shortcut: 'Ctrl+E',
            ),
          ),
      ],
    );
    if (!anchorContext.mounted) return;
    if (selected == 0) onConversationPaneTap?.call();
    if (selected == 1) onWorkspacePaneTap?.call();
  }

  Widget _layoutMenuLabel({
    required IconData icon,
    required String label,
    required String shortcut,
  }) => Row(
    children: [
      Icon(icon, size: ClawBotMenuStyle.iconSize),
      const SizedBox(width: ClawBotMenuStyle.iconGap),
      Expanded(child: Text(label)),
      const SizedBox(width: 12),
      Builder(
        builder: (context) => Text(
          shortcut,
          style: TextStyle(
            fontSize: 11,
            color: context.clawbotPalette.textTertiary,
          ),
        ),
      ),
    ],
  );

  Widget _buildPadHeader(BuildContext context) {
    final palette = context.clawbotPalette;
    final foreground = translucent
        ? visualProfile.appBarIconColor
        : palette.textPrimary;
    final titleText = activeMode == ChatSurfaceMode.workspace
        ? 'Workspace'
        : ((title?.trim().isNotEmpty ?? false)
              ? title!.trim()
              : 'New conversation');
    return TextFieldTapRegion(
      child: ColoredBox(
        key: const ValueKey('chat-app-bar-background'),
        // The Pad pane owns its surface. A second page-background fill here
        // otherwise makes the header look like a separate strip inside it.
        color: Colors.transparent,
        child: LayoutBuilder(
          builder: (context, constraints) {
            // This is the chat column's width, not the physical Pad width.
            // Keep the title readable when the two neighbouring panes open.
            final directPaneControls = constraints.maxWidth >= 600;
            final hasConversationPane = onConversationPaneTap != null;
            final hasWorkspacePane =
                showWorkspacePaneButton && onWorkspacePaneTap != null;
            final hasPaneControls = hasConversationPane || hasWorkspacePane;
            return ConstrainedBox(
              constraints: const BoxConstraints(minHeight: 80),
              child: Padding(
                padding: const EdgeInsets.symmetric(
                  horizontal: 14,
                  vertical: 12,
                ),
                child: Row(
                  children: [
                    if (showMenuButton ||
                        (directPaneControls && hasConversationPane)) ...[
                      FlClashToolbarButtonGroup(
                        key: const ValueKey('chat-app-bar-leading-group'),
                        buttonSize: 48,
                        iconSize: ClawBotCircleButton.defaultIconSize,
                        child: Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            if (showMenuButton)
                              KeyedSubtree(
                                key: tutorialMenuAnchorKey,
                                child: IconButton(
                                  key: const ValueKey(
                                    'chat-app-bar-menu-button',
                                  ),
                                  icon: const Icon(LucideIcons.chevronLeft),
                                  tooltip: 'Back to conversations',
                                  onPressed: onMenuTap,
                                ),
                              ),
                            if (directPaneControls && hasConversationPane)
                              _buildPadPaneButton(context, conversation: true),
                          ],
                        ),
                      ),
                      const SizedBox(width: 12),
                    ],
                    Expanded(
                      child: KeyedSubtree(
                        key: tutorialModeAnchorKey,
                        child: Column(
                          mainAxisSize: MainAxisSize.min,
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Tooltip(
                              message: titleText,
                              excludeFromSemantics: true,
                              child: Semantics(
                                header: true,
                                child: Text(
                                  titleText,
                                  key: const ValueKey('chat-app-bar-title'),
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                  style: TextStyle(
                                    fontSize: 20,
                                    height: 1.25,
                                    fontWeight: FontWeight.w600,
                                    color: foreground,
                                  ),
                                ),
                              ),
                            ),
                            const SizedBox(height: 4),
                            Row(
                              children: [
                                ExcludeSemantics(
                                  child: SizedBox.square(
                                    key: const ValueKey(
                                      'chat-app-bar-mode-icon',
                                    ),
                                    dimension: 14,
                                    child: isPureChatSelected
                                        ? Icon(
                                            LucideIcons.messageCircle,
                                            size: 14,
                                            color: foreground,
                                          )
                                        : AgentBrandIcon(
                                            agentId:
                                                activeAcpAgentId
                                                        ?.trim()
                                                        .isNotEmpty ==
                                                    true
                                                ? activeAcpAgentId!
                                                : 'clawbot-acp',
                                            size: 14,
                                            fallbackColor: foreground,
                                            tint: translucent
                                                ? foreground
                                                : null,
                                          ),
                                  ),
                                ),
                                const SizedBox(width: 6),
                                Expanded(
                                  child: Text(
                                    _modeLabel(),
                                    key: const ValueKey(
                                      'chat-app-bar-mode-label',
                                    ),
                                    maxLines: 1,
                                    overflow: TextOverflow.ellipsis,
                                    style: TextStyle(
                                      fontSize: 13,
                                      height: 1.2,
                                      color: translucent
                                          ? foreground.withValues(alpha: .78)
                                          : palette.textSecondary,
                                    ),
                                  ),
                                ),
                              ],
                            ),
                          ],
                        ),
                      ),
                    ),
                    const SizedBox(width: 12),
                    FlClashToolbarButtonGroup(
                      key: const ValueKey('chat-app-bar-trailing-group'),
                      buttonSize: 48,
                      iconSize: ClawBotCircleButton.defaultIconSize,
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          if (directPaneControls && hasWorkspacePane)
                            _buildPadPaneButton(context, conversation: false)
                          else if (!directPaneControls && hasPaneControls)
                            Builder(
                              builder: (anchorContext) => IconButton(
                                key: const ValueKey(
                                  'chat-app-bar-layout-button',
                                ),
                                icon: const Icon(LucideIcons.panelsTopLeft),
                                tooltip: 'Panel layout',
                                style: IconButton.styleFrom(
                                  foregroundColor:
                                      conversationPaneVisible ||
                                          workspacePaneVisible
                                      ? palette.accentPrimary
                                      : palette.textPrimary,
                                ),
                                onPressed: () => _openLayoutMenu(anchorContext),
                              ),
                            ),
                          KeyedSubtree(
                            key: tutorialActionsAnchorKey,
                            child: Builder(
                              builder: (anchorContext) => IconButton(
                                key: const ValueKey('chat-app-bar-more-button'),
                                icon: const Icon(LucideIcons.ellipsis),
                                tooltip: 'Conversation options',
                                onPressed: () =>
                                    _openActionsMenu(anchorContext),
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
            );
          },
        ),
      ),
    );
  }

  Widget _buildPadPaneButton(
    BuildContext context, {
    required bool conversation,
  }) {
    final visible = conversation
        ? conversationPaneVisible
        : workspacePaneVisible;
    final label = conversation
        ? _conversationPaneLabel()
        : _workspacePaneLabel();
    final shortcut = conversation ? 'Ctrl+B' : 'Ctrl+E';
    return MergeSemantics(
      child: Semantics(
        toggled: visible,
        child: IconButton(
          key: ValueKey(
            conversation
                ? 'chat-app-bar-sidebar-button'
                : 'chat-app-bar-workspace-button',
          ),
          icon: Icon(
            conversation ? LucideIcons.panelLeft : LucideIcons.panelRight,
          ),
          tooltip: '$label ($shortcut)',
          style: IconButton.styleFrom(
            foregroundColor: visible
                ? context.clawbotPalette.accentPrimary
                : context.clawbotPalette.textPrimary,
          ),
          onPressed: conversation ? onConversationPaneTap : onWorkspacePaneTap,
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    if (usePadLayout || onConversationPaneTap != null) {
      return _buildPadHeader(context);
    }
    final palette = context.clawbotPalette;
    final foreground = translucent
        ? visualProfile.appBarIconColor
        : palette.textPrimary;
    return TextFieldTapRegion(
      child: ColoredBox(
        key: const ValueKey('chat-app-bar-background'),
        color: translucent ? Colors.transparent : palette.pageBackground,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(14, 4, 14, 6),
          child: Row(
            children: [
              if (showMenuButton) ...[
                KeyedSubtree(
                  key: tutorialMenuAnchorKey,
                  child: ClawBotCircleButton(
                    key: const ValueKey('chat-app-bar-menu-button'),
                    icon: LucideIcons.chevronLeft,
                    size: _navigationButtonSize,
                    tapTargetSize: MaterialTapTargetSize.padded,
                    tooltip: 'Back to conversations',
                    foregroundColor: palette.textPrimary,
                    onPressed: onMenuTap,
                  ),
                ),
                const SizedBox(width: 8),
              ],
              if (onConversationPaneTap != null) ...[
                Semantics(
                  toggled: conversationPaneVisible,
                  child: ClawBotCircleButton(
                    key: const ValueKey('chat-app-bar-sidebar-button'),
                    icon: LucideIcons.panelLeft,
                    size: _navigationButtonSize,
                    tapTargetSize: MaterialTapTargetSize.padded,
                    tooltip: conversationPaneVisible
                        ? 'Hide conversations (Ctrl+B)'
                        : 'Show conversations (Ctrl+B)',
                    foregroundColor: conversationPaneVisible
                        ? palette.accentPrimary
                        : palette.textPrimary,
                    onPressed: onConversationPaneTap,
                  ),
                ),
                const SizedBox(width: 4),
              ],
              Expanded(
                child: KeyedSubtree(
                  key: tutorialModeAnchorKey,
                  child: Row(
                    children: [
                      Semantics(
                        key: const ValueKey('chat-app-bar-mode-icon'),
                        label: _modeLabel(),
                        image: true,
                        child: ExcludeSemantics(
                          child: isPureChatSelected
                              ? Icon(
                                  LucideIcons.messageCircle,
                                  size: 20,
                                  color: foreground,
                                )
                              : AgentBrandIcon(
                                  agentId:
                                      activeAcpAgentId?.trim().isNotEmpty ==
                                          true
                                      ? activeAcpAgentId!
                                      : 'clawbot-acp',
                                  size: 20,
                                  fallbackColor: foreground,
                                  tint: translucent ? foreground : null,
                                ),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        child: Text(
                          activeMode == ChatSurfaceMode.workspace
                              ? 'Workspace'
                              : ((title?.trim().isNotEmpty ?? false)
                                    ? title!
                                    : 'New conversation'),
                          key: const ValueKey('chat-app-bar-title'),
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: TextStyle(
                            fontSize: 17,
                            height: 1.3,
                            fontWeight: FontWeight.w600,
                            color: foreground,
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
              const SizedBox(width: 8),
              if (showWorkspacePaneButton && onWorkspacePaneTap != null) ...[
                Semantics(
                  toggled: workspacePaneVisible,
                  child: ClawBotCircleButton(
                    key: const ValueKey('chat-app-bar-workspace-button'),
                    icon: LucideIcons.panelRight,
                    size: _navigationButtonSize,
                    tapTargetSize: MaterialTapTargetSize.padded,
                    tooltip: workspacePaneVisible
                        ? 'Hide workspace (Ctrl+E)'
                        : 'Show workspace (Ctrl+E)',
                    foregroundColor: workspacePaneVisible
                        ? palette.accentPrimary
                        : palette.textPrimary,
                    onPressed: onWorkspacePaneTap,
                  ),
                ),
                const SizedBox(width: 4),
              ],
              KeyedSubtree(
                key: tutorialActionsAnchorKey,
                child: ClawBotCircleButton.popup(
                  key: const ValueKey('chat-app-bar-more-button'),
                  icon: LucideIcons.ellipsis,
                  size: _navigationButtonSize,
                  tapTargetSize: MaterialTapTargetSize.padded,
                  tooltip: 'Conversation options',
                  foregroundColor: palette.textPrimary,
                  onOpen: _openActionsMenu,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
