import 'dart:async';
import 'dart:math' as math;

import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:ui/widgets/flclash/elastic_press.dart';
import 'package:flutter/scheduler.dart';
import 'package:flutter/services.dart';
import 'package:lucide_icons_flutter/lucide_icons.dart';
import 'package:ui/models/chat_message_model.dart';
import 'package:ui/services/agent_avatar_service.dart';
import 'package:ui/theme/app_theme.dart';
import 'package:ui/theme/theme_context.dart';
import 'package:ui/widgets/agent_avatar.dart';
import 'package:ui/widgets/agent_brand_icon.dart';
import 'package:ui/widgets/glass_popup.dart';
import 'package:ui/widgets/flclash/liquid_glass.dart';

import '../chat_page_models.dart';
import '../utils/agent_run_timeline.dart';

/// Message anchor: A jumpable timeline entry (User Messages / AI Messages / Agent Run Group).
class ChatMessageAnchor {
  const ChatMessageAnchor({
    required this.entryKey,
    required this.isUser,
    required this.preview,
    this.agentId,
  });

  /// corresponds to [AgentRunTimelineEntry.key] for the message list jump.
  final String entryKey;
  final bool isUser;

  /// anchor nods the first line of text of the message displayed below.
  final String preview;

  /// ACP producer identity. Null means a normal ClawBot assistant message.
  final String? agentId;
}

/// Build anchor points from the message list (in order of time, old → new), and [buildAgentRunTimelineEntries]
/// The grouping is consistent: the average user/AI text message has one anchor point each, and the agent runs folded as an anchor point.
List<ChatMessageAnchor> buildChatMessageAnchors(
  List<ChatMessageModel> messages, {
  Set<String> activeTaskIds = const <String>{},
}) {
  if (messages.isEmpty) {
    return const <ChatMessageAnchor>[];
  }
  final entries = buildAgentRunTimelineEntries(
    List<ChatMessageModel>.from(messages),
    activeTaskIds: activeTaskIds,
  );
  final anchors = <ChatMessageAnchor>[];
  for (final entry in entries) {
    final message = entry.message;
    if (message != null) {
      if (message.type != 1 || (message.user != 1 && message.user != 2)) {
        continue;
      }
      final preview = _firstPreviewLine(message.text);
      if (preview.isEmpty) {
        continue;
      }
      anchors.add(
        ChatMessageAnchor(
          entryKey: entry.key,
          isUser: message.user == 1,
          preview: preview,
          agentId: message.user == 2 ? message.agentId : null,
        ),
      );
      continue;
    }
    final group = entry.group;
    // A dispatched turn that has not produced anything yet has nothing to
    // anchor to.
    if (group == null || group.isEmpty) {
      continue;
    }
    var preview = '';
    for (final visible in group.visibleMessagesNewestFirst) {
      preview = _firstPreviewLine(visible.text);
      if (preview.isNotEmpty) {
        break;
      }
    }
    if (preview.isEmpty) {
      preview = 'Working…';
    }
    anchors.add(
      ChatMessageAnchor(
        entryKey: entry.key,
        isUser: false,
        preview: preview,
        agentId: group.agentId,
      ),
    );
  }
  // entries are new → old, and anchors return in the correct order of time (old → new).
  return anchors.reversed.toList(growable: false);
}

String _firstPreviewLine(String? text) {
  final normalized = text?.trim() ?? '';
  if (normalized.isEmpty) {
    return '';
  }
  for (final line in normalized.split('\n')) {
    final candidate = line.trim();
    if (candidate.isEmpty) {
      continue;
    }
    // Cherry Studio's anchor menu is omitted after taking the first 50 characters.
    return candidate.length > 50 ? candidate.substring(0, 50) : candidate;
  }
  return '';
}

const double _kAnchorButtonSize = 34.0;

/// Stable test/accessibility hook for the modal spotlight behind the expanded
/// message-anchor fan.
const ValueKey<String> chatMessageAnchorScrimKey = ValueKey<String>(
  'chat-message-anchor-scrim',
);
const ValueKey<String> chatMessageAnchorSystemBarsScrimKey = ValueKey<String>(
  'chat-message-anchor-system-bars-scrim',
);
const ValueKey<String> chatMessageAnchorStatusBarScrimKey = ValueKey<String>(
  'chat-message-anchor-status-bar-scrim',
);
const ValueKey<String> chatMessageAnchorNavigationBarScrimKey =
    ValueKey<String>('chat-message-anchor-navigation-bar-scrim');

Color chatMessageAnchorScrimColor(BuildContext context) {
  return Colors.black.withValues(alpha: context.isDarkTheme ? 0.64 : 0.46);
}

/// Extends the anchor spotlight into the status-bar and gesture-navigation
/// insets that sit outside the chat page's [SafeArea]. The annotation also
/// switches system foregrounds to light while the dark scrim is visible.
class ChatMessageAnchorSystemBarsScrim extends StatelessWidget {
  const ChatMessageAnchorSystemBarsScrim({super.key, required this.expanded});

  final bool expanded;

  @override
  Widget build(BuildContext context) {
    final viewPadding = MediaQuery.viewPaddingOf(context);
    final overlayStyle = AppTheme.overlayStyleForBrightness(
      expanded ? Brightness.dark : Theme.of(context).brightness,
    );
    final duration = Duration(milliseconds: expanded ? 360 : 240);
    // AnimatedOpacity's curve is evaluated on forward progress even while its
    // target falls from 1 to 0. easeOut therefore matches the center scrim's
    // reverse controller value transformed by reverseCurve=easeIn.
    const curve = Curves.easeOutCubic;
    final color = chatMessageAnchorScrimColor(context);

    return AnnotatedRegion<SystemUiOverlayStyle>(
      key: chatMessageAnchorSystemBarsScrimKey,
      value: overlayStyle,
      child: IgnorePointer(
        child: Stack(
          fit: StackFit.expand,
          children: [
            if (viewPadding.top > 0)
              Positioned(
                left: 0,
                top: 0,
                right: 0,
                height: viewPadding.top,
                child: AnimatedOpacity(
                  key: chatMessageAnchorStatusBarScrimKey,
                  opacity: expanded ? 1 : 0,
                  duration: duration,
                  curve: curve,
                  child: ColoredBox(color: color),
                ),
              ),
            if (viewPadding.bottom > 0)
              Positioned(
                left: 0,
                right: 0,
                bottom: 0,
                height: viewPadding.bottom,
                child: AnimatedOpacity(
                  key: chatMessageAnchorNavigationBarScrimKey,
                  opacity: expanded ? 1 : 0,
                  duration: duration,
                  curve: curve,
                  child: ColoredBox(color: color),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

/// Circle fan layout: with a button as the center, the anchor point falls from the top (-90°) to the front left (-180°)
/// on the quarter of the arc, a screen of 5 slots; an earlier anchor point is exposed by rotating the ring.
const double _kFanRadius = 132.0;
const int _kFanVisibleSlots = 5;
const double _kFanSlotAngle = (math.pi / 2) / (_kFanVisibleSlots - 1);
const double _kFanTopAngle = -math.pi / 2;

/// The anchor hit the ring belt (the distance between the finger and the center of the circle is counted as falling on the ring in this range).
const double _kFanHitBandInner = _kFanRadius - 58.0;
const double _kFanHitBandOuter = _kFanRadius + 62.0;

/// Suspension layer canvas size: accommodates radius + avatar magnification + text label.
const double _kFanCanvasExtent = 208.0;

const double _kAnchorAvatarSize = 26.0;

/// Cherry Studio dock Amplification: Linear attenuation by angle-to-point distance (slot unit).
const double _kAnchorMagnifyScale = 0.32;
const double _kAnchorMagnifySpanSlots = 1.15;

/// Cherry Studio MessageAnchorLine transition curve cubic-bezier(0.25, 1, 0.5, 1).
const Cubic _kAnchorEaseOutQuart = Cubic(0.25, 1, 0.5, 1);

/// Dispersion animation: The wrong peak step length of the adjacent trough is spanned with the animation interval of a single anchor point.
const double _kFanStaggerStep = 0.07;
const double _kFanStaggerMaxStart = 0.42;
const double _kFanRevealSpan = 0.58;

//Static transparency: The farther away from the latest anchor point along the arc (the earlier the message) the lighter (Cherry's distance gradient).
const double _kFanIdleOpacityStep = 0.11;
const double _kFanIdleOpacityFloor = 0.5;

/// Message anchor point navigation in the upper right corner of the chat input box:
/// Click the gallery-vertical-end button, and the anchor points the button to split the center to the top left into a circle
/// (Each anchor is a message avatar + first line text), timing along the arc from top to bottom, from right to left:
//The arctop (right above the button) is the earliest message in the visible window, and the closer to the left, the newer.
/// Click the anchor point to smoothly jump to the corresponding message; when the anchor point is more than one screen, it can be dragged along the ring and rotated earlier.
/// History. It also supports long press the button and slides directly to the anchor point, near the anchor dock amplification, loose hand-hopping.
class ChatMessageAnchorBar extends StatefulWidget {
  const ChatMessageAnchorBar({
    super.key,
    required this.messages,
    required this.activeAgentTurnIds,
    required this.conversationSignature,
    required this.bottomInset,
    required this.visible,
    required this.onJumpToEntry,
    this.onExpandedChanged,
  });

  final List<ChatMessageModel> messages;
  final Set<String> activeAgentTurnIds;

  /// Session/mode identifier, closing the panel immediately when changed.
  final String conversationSignature;

  //The distance at the bottom of the button from the bottom of the Stack (including the height of the composer and the strap above it,
  /// Passed by the parent layer frame by frame, with the keyboard lifting to maintain fit).
  final double bottomInset;
  final bool visible;
  final Future<bool> Function(String entryKey) onJumpToEntry;

  /// Panel expansion state change callback (unveiled to true). The parents thus close the Scaffold drawer during the expansion.
  /// Edge side slip gesture, to avoid the expansion of the anchor point after the light slip from left to right gently trigger home_drawer.
  final ValueChanged<bool>? onExpandedChanged;

  @override
  State<ChatMessageAnchorBar> createState() => _ChatMessageAnchorBarState();
}

class _ChatMessageAnchorBarState extends State<ChatMessageAnchorBar>
    with SingleTickerProviderStateMixin {
  late final AnimationController _expandController = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 360),
    reverseDuration: const Duration(milliseconds: 240),
  );
  late final Animation<double> _scrimOpacity = CurvedAnimation(
    parent: _expandController,
    curve: Curves.easeOutCubic,
    reverseCurve: Curves.easeInCubic,
  );
  final GlobalKey _fanBoxKey = GlobalKey();

  bool _expanded = false;
  bool _buttonPressed = false;
  bool _dragSelecting = false;

  /// The groove coordinate of the finger on the ring (including rotation), null indicates that it is not selected.
  double? _dragSlotPosition;
  int? _activeDragIndex;

  /// The rotation of the ring (slot unit). The anchor point is arranged in a straight order of time (index 0 as early as possible).
  /// item i Fall in the slot i -_ringScroll: the latest one-screen anchor point visible when taking the maximum value (default),
  /// Reduce the amount of rotation and turn the earlier anchor point to the arc.
  double _ringScroll = 0;
  double? _panLastSlotPosition;

  ObservableChatMessageList? _observableMessages;
  List<ChatMessageAnchor> _anchorsCache = const <ChatMessageAnchor>[];
  List<ChatMessageModel>? _anchorsCacheSource;
  int _anchorsCacheRevision = -1;
  int _anchorsCacheLength = -1;
  Set<String>? _anchorsCacheTaskIds;

  @override
  void initState() {
    super.initState();
    _bindObservableMessages(widget.messages);
    AgentAvatarService.ensureLoaded();
  }

  @override
  void didUpdateWidget(covariant ChatMessageAnchorBar oldWidget) {
    super.didUpdateWidget(oldWidget);
    _bindObservableMessages(widget.messages);
    if (oldWidget.conversationSignature != widget.conversationSignature) {
      _collapseImmediately();
    } else if (!widget.visible && _expanded) {
      _setExpanded(false);
    }
  }

  @override
  void dispose() {
    // The expansion was removed and remitted once, so that the drawer of the parent layer was kept off.
    if (_expanded) {
      final callback = widget.onExpandedChanged;
      if (callback != null) {
        SchedulerBinding.instance.addPostFrameCallback((_) => callback(false));
      }
    }
    _observableMessages?.removeListener(_handleObservableMessagesChanged);
    _expandController.dispose();
    super.dispose();
  }

  /// Notify the parent layer to expand the state change. The build stage (such as didUpdateWidget) triggers the delay to the end of the frame,
  /// Avoid simultaneous calls to setState during the parent build.
  void _notifyExpandedChanged(bool value) {
    final callback = widget.onExpandedChanged;
    if (callback == null) {
      return;
    }
    if (SchedulerBinding.instance.schedulerPhase ==
        SchedulerPhase.persistentCallbacks) {
      SchedulerBinding.instance.addPostFrameCallback((_) {
        if (mounted) {
          callback(value);
        }
      });
    } else {
      callback(value);
    }
  }

  void _bindObservableMessages(List<ChatMessageModel> messages) {
    final nextObservable = messages is ObservableChatMessageList
        ? messages
        : null;
    if (identical(_observableMessages, nextObservable)) {
      return;
    }
    _observableMessages?.removeListener(_handleObservableMessagesChanged);
    _observableMessages = nextObservable;
    _observableMessages?.addListener(_handleObservableMessagesChanged);
  }

  void _handleObservableMessagesChanged() {
    if (!mounted) {
      return;
    }
    // The flow-up body is a content-level change that does not affect the anchor structure and skips reconstruction.
    if (_observableMessages?.lastMutationKind ==
        ChatMessageListMutationKind.content) {
      return;
    }
    setState(() {});
    if (_expanded && _resolveAnchors().isEmpty) {
      _setExpanded(false);
    }
  }

  List<ChatMessageAnchor> _resolveAnchors() {
    final source = widget.messages;
    final observable = source is ObservableChatMessageList ? source : null;
    final revision = observable?.structureRevision ?? -1;
    // The observable source is cached according to structureRevision; normal List source by instance + length
    // The bottom of the pocket (the path appears only before the session runtime is established, usually an empty list).
    if (identical(_anchorsCacheSource, source) &&
        _anchorsCacheRevision == revision &&
        _anchorsCacheLength == source.length &&
        setEquals(_anchorsCacheTaskIds, widget.activeAgentTurnIds)) {
      return _anchorsCache;
    }
    final anchors = buildChatMessageAnchors(
      source,
      activeTaskIds: widget.activeAgentTurnIds,
    );
    _anchorsCache = anchors;
    _anchorsCacheSource = source;
    _anchorsCacheRevision = revision;
    _anchorsCacheLength = source.length;
    _anchorsCacheTaskIds = Set<String>.from(widget.activeAgentTurnIds);
    return anchors;
  }

  double get _maxRingScroll {
    final anchorCount = _resolveAnchors().length;
    return math.max(0, anchorCount - _kFanVisibleSlots).toDouble();
  }

  void _setExpanded(bool next) {
    if (_expanded == next) {
      return;
    }
    setState(() {
      _expanded = next;
      if (next) {
        // By default, the latest one-screen anchor (time-order, latest at the lower left end of the arc).
        _ringScroll = _maxRingScroll;
      } else {
        _clearDragState(notify: false);
      }
    });
    if (next) {
      _expandController.forward();
    } else {
      _expandController.reverse();
    }
    _notifyExpandedChanged(next);
  }

  void _collapseImmediately() {
    final wasExpanded = _expanded;
    _clearDragState(notify: false);
    _expanded = false;
    _ringScroll = 0;
    _expandController.value = 0;
    if (wasExpanded) {
      _notifyExpandedChanged(false);
    }
  }

  void _clearDragState({bool notify = true}) {
    if (!_dragSelecting &&
        _dragSlotPosition == null &&
        _activeDragIndex == null) {
      return;
    }
    void reset() {
      _dragSelecting = false;
      _dragSlotPosition = null;
      _activeDragIndex = null;
    }

    if (notify && mounted) {
      setState(reset);
    } else {
      reset();
    }
  }

  Future<void> _jumpToAnchor(ChatMessageAnchor anchor) async {
    HapticFeedback.lightImpact();
    _setExpanded(false);
    await widget.onJumpToEntry(anchor.entryKey);
  }

  // ==================== polar coordinate conversion ====================

  /// The center of the circle in the canvas = the center of the button (the bottom right corner of the canvas).
  static const Offset _fanCenter = Offset(_kFanCanvasExtent, _kFanCanvasExtent);

  /// The angle of the slot s: s=0 directly above, s=4 is on the left; increase the counterclockwise with s (down on the screen).
  double _slotAngle(double slotPosition) {
    return _kFanTopAngle - slotPosition * _kFanSlotAngle;
  }

  /// anchor index The trough coordinates of the current location (affected by the rotation of the ring).
  double _slotPositionOf(int index) => index - _ringScroll;

  /// Finger canvas coordinates → The distance between the groove coordinates of the circle and the center.
  ({double slotPosition, double distance}) _fingerRingPosition(
    Offset canvasLocal,
  ) {
    final v = canvasLocal - _fanCenter;
    final distance = v.distance;
    var angle = math.atan2(v.dy, v.dx);
    // The arc is located (-π, -π/2) (top-left quadrant); the lower half converges to the nearest arc.
    if (angle > 0) {
      angle = angle > math.pi / 2 ? -math.pi : _kFanTopAngle;
    }
    final slotPosition = (_kFanTopAngle - angle) / _kFanSlotAngle;
    return (slotPosition: slotPosition, distance: distance);
  }

  bool _isWithinRingBand(double distance) {
    return distance >= _kFanHitBandInner && distance <= _kFanHitBandOuter;
  }

  // ==================== long press + swipe to select ====================

  void _handleButtonLongPressStart(LongPressStartDetails details) {
    HapticFeedback.mediumImpact();
    setState(() {
      _dragSelecting = true;
    });
    _setExpanded(true);
    _updateDragSelection(details.globalPosition);
  }

  void _handleButtonLongPressMove(LongPressMoveUpdateDetails details) {
    if (!_dragSelecting || !_expanded) {
      return;
    }
    _updateDragSelection(details.globalPosition);
  }

  void _handleButtonLongPressEnd(LongPressEndDetails details) {
    if (!_dragSelecting) {
      return;
    }
    final anchors = _resolveAnchors();
    final activeIndex = _activeDragIndex;
    if (activeIndex != null &&
        activeIndex >= 0 &&
        activeIndex < anchors.length) {
      unawaited(_jumpToAnchor(anchors[activeIndex]));
    }
    _clearDragState();
  }

  void _handleButtonLongPressCancel() {
    _clearDragState();
  }

  void _updateDragSelection(Offset globalPosition) {
    final fanBox =
        findActiveRenderObject(_fanBoxKey.currentContext) as RenderBox?;
    if (fanBox == null || !fanBox.hasSize) {
      return;
    }
    final ring = _fingerRingPosition(fanBox.globalToLocal(globalPosition));
    if (!_isWithinRingBand(ring.distance)) {
      if (_dragSlotPosition != null || _activeDragIndex != null) {
        setState(() {
          _dragSlotPosition = null;
          _activeDragIndex = null;
        });
      }
      return;
    }
    var slotPosition = ring.slotPosition;
    var nextRingScroll = _ringScroll;
    // When the fingers slide through the two ends of the arc, the ring rotates, and you can read the entire history once.
    const lowerEdge = 0.3;
    final upperEdge = _kFanVisibleSlots - 1 - 0.3;
    if (slotPosition < lowerEdge) {
      nextRingScroll += (slotPosition - lowerEdge) * 0.38;
    } else if (slotPosition > upperEdge) {
      nextRingScroll += (slotPosition - upperEdge) * 0.38;
    }
    nextRingScroll = nextRingScroll.clamp(0.0, _maxRingScroll);
    slotPosition = slotPosition.clamp(-0.6, _kFanVisibleSlots - 1 + 0.6);
    final anchors = _resolveAnchors();
    final nearestIndex = (slotPosition + nextRingScroll).round();
    final nextIndex =
        (nearestIndex >= 0 &&
            nearestIndex < anchors.length &&
            ((slotPosition + nextRingScroll) - nearestIndex).abs() <= 0.55)
        ? nearestIndex
        : null;
    if (_dragSlotPosition == slotPosition &&
        _activeDragIndex == nextIndex &&
        nextRingScroll == _ringScroll) {
      return;
    }
    if (nextIndex != _activeDragIndex && nextIndex != null) {
      HapticFeedback.selectionClick();
    }
    setState(() {
      _dragSlotPosition = slotPosition;
      _activeDragIndex = nextIndex;
      _ringScroll = nextRingScroll;
    });
  }

  // ==================== Ring rotation (normal drag) ====================

  void _handleFanPanStart(DragStartDetails details) {
    final fanBox =
        findActiveRenderObject(_fanBoxKey.currentContext) as RenderBox?;
    if (fanBox == null || !fanBox.hasSize) {
      return;
    }
    final ring = _fingerRingPosition(
      fanBox.globalToLocal(details.globalPosition),
    );
    // Only by starting from the ring belt can you rotate the ring to avoid ordinary sliding near the swallowing panel.
    _panLastSlotPosition = _isWithinRingBand(ring.distance)
        ? ring.slotPosition
        : null;
  }

  void _handleFanPanUpdate(DragUpdateDetails details) {
    final fanBox =
        findActiveRenderObject(_fanBoxKey.currentContext) as RenderBox?;
    if (fanBox == null || !fanBox.hasSize) {
      return;
    }
    final ring = _fingerRingPosition(
      fanBox.globalToLocal(details.globalPosition),
    );
    final last = _panLastSlotPosition;
    if (last == null || _maxRingScroll <= 0) {
      return;
    }
    _panLastSlotPosition = ring.slotPosition;
    // Turntable follower: The caught anchor follows the finger along the arc.
    final next = (_ringScroll + (last - ring.slotPosition)).clamp(
      0.0,
      _maxRingScroll,
    );
    if (next != _ringScroll) {
      setState(() => _ringScroll = next);
    }
  }

  void _handleFanPanEnd(DragEndDetails details) {
    _panLastSlotPosition = null;
    // After loose hands to the integer groove bit, to avoid the ring stop at half the groove.
    final snapped = _ringScroll.roundToDouble().clamp(0.0, _maxRingScroll);
    if (snapped != _ringScroll) {
      setState(() => _ringScroll = snapped);
    }
  }

  // ==================== animation value ====================

  /// Progress of a single slot in a divergent animation: the closer the button is directly above the first appearance
  /// (Reverse suction back when putting), the curve is easeOutQuart with Cherry.
  double _slotRevealProgress(double slotPosition, double controllerValue) {
    final clamped = slotPosition.clamp(0.0, _kFanVisibleSlots + 1.0);
    final start = math.min(clamped * _kFanStaggerStep, _kFanStaggerMaxStart);
    final end = math.min(start + _kFanRevealSpan, 1.0);
    final local = ((controllerValue - start) / (end - start)).clamp(0.0, 1.0);
    return _kAnchorEaseOutQuart.transform(local);
  }

  /// Stationary transparency: the farther away (early) the arc from the latest anchor point;
  /// When swiping the selection, use Cherry's 0.5 + p.
  double _restingOpacity(int index, double slotPosition) {
    final drag = _dragSlotPosition;
    if (drag != null) {
      final p = _magnifyFactor(index);
      return (0.5 + p).clamp(0.5, 1.0);
    }
    final newestSlot = (_resolveAnchors().length - 1) - _ringScroll;
    final stepsFromNewest = math.max(0, newestSlot - slotPosition);
    return math.max(
      _kFanIdleOpacityFloor,
      1.0 - stepsFromNewest * _kFanIdleOpacityStep,
    );
  }

  /// The anchor point that crosses the two ends of the arc fades away (the transition of revealing/received when the ring rotates).
  double _edgeFade(double slotPosition) {
    const fadeSpan = 0.55;
    if (slotPosition < 0) {
      return (1 + slotPosition / fadeSpan).clamp(0.0, 1.0);
    }
    final overshoot = slotPosition - (_kFanVisibleSlots - 1);
    if (overshoot > 0) {
      return (1 - overshoot / fadeSpan).clamp(0.0, 1.0);
    }
    return 1;
  }

  double _magnifyFactor(int index) {
    final drag = _dragSlotPosition;
    if (drag == null) {
      return 0;
    }
    final distance = ((drag + _ringScroll) - index).abs();
    return math.max(0, 1 - distance / _kAnchorMagnifySpanSlots);
  }

  // ==================== build ====================

  @override
  Widget build(BuildContext context) {
    final anchors = _resolveAnchors();
    final showButton = widget.visible && anchors.isNotEmpty;
    return Stack(
      children: [
        // Always mount to avoid the flow of gestures inserted into the front child interrupt button when you press the extension.
        // The mask is located behind the fan anchor and the inlet button, so only these two parts maintain the foreground brightness.
        Positioned.fill(
          child: IgnorePointer(
            ignoring: !_expanded,
            child: FadeTransition(
              key: chatMessageAnchorScrimKey,
              opacity: _scrimOpacity,
              child: GestureDetector(
                behavior: HitTestBehavior.opaque,
                onTap: () => _setExpanded(false),
                child: ColoredBox(color: chatMessageAnchorScrimColor(context)),
              ),
            ),
          ),
        ),
        // Circle canvas: Align the center of the button in the lower right corner, covering the fan area at the top left of the button.
        Positioned(
          right: 24 + _kAnchorButtonSize / 2 - _kFanCanvasExtent,
          bottom:
              widget.bottomInset + _kAnchorButtonSize / 2 - _kFanCanvasExtent,
          width: _kFanCanvasExtent * 2,
          height: _kFanCanvasExtent * 2,
          child: IgnorePointer(
            ignoring: !_expanded,
            child: _buildFanCanvas(anchors),
          ),
        ),
        Positioned(
          right: 24,
          bottom: widget.bottomInset,
          child: IgnorePointer(
            ignoring: !showButton,
            child: TweenAnimationBuilder<double>(
              tween: Tween(begin: showButton ? 1 : 0, end: showButton ? 1 : 0),
              duration: const Duration(milliseconds: 180),
              curve: Curves.easeOutCubic,
              builder: (context, opacity, child) => LiquidGlassFade(
                opacity: AlwaysStoppedAnimation(opacity),
                child: child,
              ),
              child: _buildAnchorButton(),
            ),
          ),
        ),
      ],
    );
  }

  Widget _buildFanCanvas(List<ChatMessageAnchor> anchors) {
    return AnimatedBuilder(
      animation: _expandController,
      builder: (context, _) {
        final children = <Widget>[];
        Widget? activeChild;
        if (_expandController.value > 0.001) {
          for (var index = 0; index < anchors.length; index++) {
            final slotPosition = _slotPositionOf(index);
            // Only build anchor points near visible arc segments.
            if (slotPosition < -1.2 || slotPosition > _kFanVisibleSlots + 0.2) {
              continue;
            }
            final item = _buildFanItem(index, anchors[index], slotPosition);
            if (_activeDragIndex == index && _dragSlotPosition != null) {
              activeChild = item;
            } else {
              children.add(item);
            }
          }
          if (activeChild != null) {
            // Select the anchor point to be placed at the top, and the labels that are enlarged and expanded are not obscured by the adjacent anchor point.
            children.add(activeChild);
          }
        }
        return GestureDetector(
          behavior: HitTestBehavior.translucent,
          onPanStart: _handleFanPanStart,
          onPanUpdate: _handleFanPanUpdate,
          onPanEnd: _handleFanPanEnd,
          child: SizedBox.expand(
            child: Stack(
              key: _fanBoxKey,
              clipBehavior: Clip.none,
              children: children,
            ),
          ),
        );
      },
    );
  }

  Widget _buildFanItem(
    int index,
    ChatMessageAnchor anchor,
    double slotPosition,
  ) {
    final reveal = _slotRevealProgress(slotPosition, _expandController.value);
    if (reveal <= 0.001) {
      return const SizedBox.shrink();
    }
    // Expand: From the center of the button along the radius outwards, and at the same time from the top of the arc to their own slot fan.
    final angle = _lerpDouble(
      _slotAngle(math.min(slotPosition, 0.0)),
      _slotAngle(slotPosition),
      reveal,
    );
    final radius = _kFanRadius * (0.30 + 0.70 * reveal);
    final centerX = _fanCenter.dx + radius * math.cos(angle);
    final centerY = _fanCenter.dy + radius * math.sin(angle);
    final opacity =
        (reveal *
                _restingOpacity(index, slotPosition) *
                _edgeFade(slotPosition))
            .clamp(0.0, 1.0);
    if (opacity <= 0.004) {
      return const SizedBox.shrink();
    }
    final magnify = _magnifyFactor(index);
    final active = _dragSlotPosition != null && _activeDragIndex == index;
    // Put a large number of directly follow the angle distance of the finger (macOS doctor type straight out) without the active mutation.
    final scale = (0.35 + 0.65 * reveal) * (1 + _kAnchorMagnifyScale * magnify);
    const itemExtent = 96.0;
    return Positioned(
      left: centerX - itemExtent / 2,
      top: centerY - _kAnchorAvatarSize / 2 - 4,
      width: itemExtent,
      child: Opacity(
        opacity: opacity,
        child: Transform.scale(
          scale: scale,
          alignment: Alignment.topCenter,
          child: _buildAnchorItemContent(anchor, index: index, active: active),
        ),
      ),
    );
  }

  Widget _buildAnchorItemContent(
    ChatMessageAnchor anchor, {
    required int index,
    required bool active,
  }) {
    final palette = context.clawbotPalette;
    final isDark = context.isDarkTheme;
    final labelBackground = active
        ? palette.accentPrimary.withValues(alpha: isDark ? 0.96 : 0.94)
        : palette.surfacePrimary.withValues(alpha: isDark ? 0.94 : 0.96);
    final inactiveLabelBorder = isDark
        ? Colors.white.withValues(alpha: 0.14)
        : palette.borderStrong.withValues(alpha: 0.78);
    final labelBorder = active
        ? palette.accentPrimary.withValues(alpha: isDark ? 0.54 : 0.42)
        : inactiveLabelBorder;
    final labelShadow = Colors.black.withValues(alpha: isDark ? 0.36 : 0.16);
    final labelColor = active
        ? _foregroundForFill(palette.accentPrimary)
        : palette.textPrimary;
    // The label of the adjacent anchor point is wrong (fixed by anchor singularity, stable with the ring rotation),
    // Avoid collisions with almost the same platoon of labels near the arctop.
    final labelDrop = index.isOdd ? 13.0 : 0.0;
    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onTap: () => unawaited(_jumpToAnchor(anchor)),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          _buildAnchorAvatar(anchor),
          SizedBox(height: 3 + labelDrop),
          // The anchor point will be pressed above the chat content, and the label needs to be solid enough to layer the text.
          Container(
            constraints: BoxConstraints(maxWidth: active ? 92 : 78),
            padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2.5),
            decoration: BoxDecoration(
              color: labelBackground,
              borderRadius: BorderRadius.circular(9),
              border: Border.all(color: labelBorder, width: 0.6),
              boxShadow: [
                BoxShadow(
                  color: labelShadow,
                  blurRadius: active ? 10 : 8,
                  offset: const Offset(0, 3),
                ),
              ],
            ),
            child: Text(
              anchor.preview,
              maxLines: 1,
              textAlign: TextAlign.center,
              style: TextStyle(
                fontSize: 9.5,
                height: 1.25,
                fontWeight: active ? FontWeight.w600 : FontWeight.w500,
                color: labelColor,
                overflow: TextOverflow.ellipsis,
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildAnchorAvatar(ChatMessageAnchor anchor) {
    if (anchor.isUser) {
      final palette = context.clawbotPalette;
      final isDark = context.isDarkTheme;
      return Container(
        width: _kAnchorAvatarSize,
        height: _kAnchorAvatarSize,
        decoration: BoxDecoration(
          shape: BoxShape.circle,
          color: isDark
              ? palette.surfacePrimary.withValues(alpha: 0.58)
              : Colors.white.withValues(alpha: 0.96),
          boxShadow: [
            BoxShadow(
              color: Colors.black.withValues(alpha: isDark ? 0.30 : 0.14),
              blurRadius: 8,
              offset: const Offset(0, 3),
            ),
          ],
        ),
        child: Icon(LucideIcons.user, size: 15, color: palette.textSecondary),
      );
    }
    final agentId = anchor.agentId?.trim() ?? '';
    if (agentId.isNotEmpty && agentId != 'clawbot-acp') {
      return AgentBrandIcon(agentId: agentId, size: _kAnchorAvatarSize);
    }
    return ValueListenableBuilder<AgentAvatarState>(
      valueListenable: AgentAvatarService.avatarStateNotifier,
      builder: (context, state, _) => AgentAvatarCircle(
        state: state,
        size: _kAnchorAvatarSize,
        showBorder: false,
      ),
    );
  }

  Widget _buildAnchorButton() {
    final palette = context.clawbotPalette;
    final glass = LiquidGlassScope.of(context);
    return FlClashElasticPress(
      enabled: glass,
      child: Listener(
        onPointerDown: (_) => _setButtonPressed(true),
        onPointerUp: (_) => _setButtonPressed(false),
        onPointerCancel: (_) => _setButtonPressed(false),
        child: GestureDetector(
          behavior: HitTestBehavior.opaque,
          onTap: () => _setExpanded(!_expanded),
          onLongPressStart: _handleButtonLongPressStart,
          onLongPressMoveUpdate: _handleButtonLongPressMove,
          onLongPressEnd: _handleButtonLongPressEnd,
          onLongPressCancel: _handleButtonLongPressCancel,
          child: AnimatedScale(
            scale: !glass && _buttonPressed ? 0.90 : 1,
            duration: const Duration(milliseconds: 140),
            curve: Curves.easeOutCubic,
            child: AnimatedBuilder(
              animation: _expandController,
              builder: (context, _) {
                final t = _expandController.value.clamp(0.0, 1.0);
                return _buildButtonSurface(
                  expansion: t,
                  child: Center(
                    child: Icon(
                      LucideIcons.galleryVerticalEnd,
                      size: 16,
                      color: Color.lerp(
                        palette.textTertiary,
                        palette.accentPrimary,
                        t,
                      ),
                    ),
                  ),
                );
              },
            ),
          ),
        ),
      ),
    );
  }

  void _setButtonPressed(bool pressed) {
    // A held pointer can still deliver its release after this route is gone.
    if (mounted && _buttonPressed != pressed) {
      setState(() => _buttonPressed = pressed);
    }
  }

  Widget _buildButtonSurface({
    required Widget child,
    required double expansion,
  }) {
    final palette = context.clawbotPalette;
    if (LiquidGlassScope.of(context)) {
      return SizedBox.square(
        dimension: _kAnchorButtonSize,
        child: LiquidGlass(
          style: LiquidGlassStyle.regular(Theme.of(context).colorScheme),
          clipper: const ShapeBorderClipper(shape: CircleBorder()),
          pressed: _buttonPressed,
          child: child,
        ),
      );
    }
    return Container(
      width: _kAnchorButtonSize,
      height: _kAnchorButtonSize,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        color: Color.lerp(
          palette.surfacePrimary,
          palette.surfaceElevated,
          expansion,
        ),
        border: Border.all(color: palette.borderSubtle, width: 0.5),
        boxShadow: [
          BoxShadow(
            color: palette.shadowColor,
            blurRadius: 14,
            offset: const Offset(0, 4),
          ),
        ],
      ),
      child: child,
    );
  }

  static double _lerpDouble(double a, double b, double t) => a + (b - a) * t;

  static Color _foregroundForFill(Color fill) {
    final whiteContrast = _contrastRatio(fill, Colors.white);
    final darkContrast = _contrastRatio(fill, const Color(0xFF101418));
    return whiteContrast >= darkContrast
        ? Colors.white
        : const Color(0xFF101418);
  }

  static double _contrastRatio(Color a, Color b) {
    final aLuminance = a.computeLuminance();
    final bLuminance = b.computeLuminance();
    final lighter = math.max(aLuminance, bLuminance);
    final darker = math.min(aLuminance, bLuminance);
    return (lighter + 0.05) / (darker + 0.05);
  }
}
