import 'dart:async';

import 'package:flutter/material.dart';
import 'package:ui/widgets/flclash/popup.dart';

//Horizontal positioning strategy.
enum GlassPopupHorizontalPlacement {
  /// Default: popup edges align the anchor edges.
  /// anchor on the right side of the screen → popup right aligned to the right of the anchor;
  /// anchor On the left half of the screen → popup to the left of the alignment anchor left.
  /// A drop-down menu for button triggers (Agent model, permissions, smart island model selector, etc.).
  edgeAlign,

  /// popup The horizontal center aligns the anchor center.
  /// Suitable for the context menu of "Where to Pump" - Long press the message bubble.
  /// So the midpoint of the top side of the popup is just below the contact point, and it will no longer "turn to the left of the contact".
  centerOnAnchor,

  /// popup Horizontal censored on the screen.
  /// Suitable for scenes where the width of the popup is much larger than the trigger - Terminal environment variable card (340 wide,
  /// But the trigger button is only 24 wide, and aligning the anchor will make the popup almost across the entire screen,
  //Visually, it doesn't matter to the button. Then become "the central card with the input bar".
  centerOnScreen,
}

/// Popup packaging for OverlayEntry scenes: Repositioning of [GlassPopupRoute]
/// Algorithms and FlClash source control deformation animations, but not [Navigator].
///
/// Why not go Navigator: Open the menu when the input box is focused + soft keyboard is played, [Navigator.push] →
/// [ModalRoute.didPush] will adjust `setFirstFocus` to grab the focus from TextField to popup
/// On the FocusScope, TextField is out of focus → Soft keyboard collapse → Input field sinks → popup anchor
/// (popup pop-up moment press the button screen coordinates calculated [Rect]) stop at the "original high position" and the button staggered.
/// The key pit here is the judgment condition in `ModalRoute.didPush`
/// `navigator.widget.requestFocus`(from Navigator),**Not** The Route –
/// So it's no use passing `requestFocus: false` to [PopupRoute]. You can only skip the Navigator completely.
///
/// Usage: Put this widget into [OverlayEntry] and pass one
/// `GlobalKey<GlassPopupOverlayContentState>`.Adjust after the selection.
/// [GlassPopupOverlayContentState.playReverse] After the animation is sold and then entry
//Overlay in `remove()`.
class GlassPopupOverlayContent extends StatefulWidget {
  const GlassPopupOverlayContent({
    super.key,
    required this.anchor,
    required this.child,
    this.source,
    this.placementAnchor,
    this.preferBelow = true,
    this.verticalGap = 6,
    this.overlapAnchor = true,
    this.screenPadding = const EdgeInsets.all(8),
    this.unfoldAlignment,
    this.horizontalPlacement = GlassPopupHorizontalPlacement.edgeAlign,
    this.duration = FlClashPopupMotion.openingDuration,
    this.reverseDuration,
    this.curve = Curves.easeOutCubic,
    this.reverseCurve = Curves.easeInCubic,
  });

  final Rect anchor;
  final Widget child;
  final FlClashPopupSourceLease? source;

  /// Optional panel alignment, independent of the real source used by the morph.
  /// Composer menus can align to the editor edge while returning to their button.
  final Rect? placementAnchor;
  final bool preferBelow;
  final double verticalGap;

  /// List menus cover their trigger. Set false for tooltips and editor cards.
  /// [verticalGap] only applies when the popup is adjacent to its anchor.
  final bool overlapAnchor;
  final EdgeInsets screenPadding;
  final Alignment? unfoldAlignment;
  final GlassPopupHorizontalPlacement horizontalPlacement;
  final Duration duration;
  final Duration? reverseDuration;
  final Curve curve;
  final Curve reverseCurve;

  @override
  State<GlassPopupOverlayContent> createState() =>
      GlassPopupOverlayContentState();
}

class GlassPopupOverlayContentState extends State<GlassPopupOverlayContent>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller;
  bool _reduceMotion = false;
  bool _closing = false;

  Duration get _reverseDuration =>
      widget.reverseDuration ??
      FlClashPopupMotion.closingDurationFor(hasSource: widget.source != null);

  @override
  void initState() {
    super.initState();
    _controller = AnimationController(
      vsync: this,
      duration: widget.duration,
      reverseDuration: _reverseDuration,
    );
    _controller.addStatusListener(_handleStatus);
    _controller.forward();
  }

  void _handleStatus(AnimationStatus status) {
    if (_closing && status == AnimationStatus.dismissed) {
      // The renderer retires its return surface at dismissed. Reveal the live
      // control in that same frame; lease disposal still belongs to the owner.
      widget.source?.reveal();
    }
  }

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _reduceMotion = MediaQuery.disableAnimationsOf(context);
    if (_reduceMotion) _controller.value = 1;
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  /// Trigger the collection animation. Returns [Future] resolve when the animation is complete; the caller should then put the outer layer.
  /// [OverlayEntry] from [Overlay] `remove()`.
  Future<void> playReverse() async {
    if (!mounted) return;
    _closing = true;
    try {
      if (_reduceMotion) {
        _controller.value = 0;
        return;
      }
      await FlClashPopupMotion.close(_controller, duration: _reverseDuration);
    } on TickerCanceled {
      // On the way to the removal is disposed, exit normally.
    }
  }

  @override
  Widget build(BuildContext context) {
    final mediaQuery = MediaQuery.of(context);
    final overlay = Overlay.maybeOf(context)?.context.findRenderObject();
    final anchor =
        widget.source?.rectIn(overlay is RenderBox ? overlay : null) ??
        widget.anchor;
    return CustomSingleChildLayout(
      delegate: _GlassPopupLayoutDelegate(
        anchor: widget.placementAnchor ?? anchor,
        preferBelow: widget.preferBelow,
        verticalGap: widget.verticalGap,
        overlapAnchor: widget.overlapAnchor,
        screenPadding: widget.screenPadding,
        // Root overlays keep full-screen coordinates when the IME opens.
        mediaPadding: mediaQuery.padding + mediaQuery.viewInsets,
        textDirection: Directionality.of(context),
        explicitUnfoldAlignment: widget.unfoldAlignment,
        horizontalPlacement: widget.horizontalPlacement,
      ),
      child: FlClashPopupTransition(
        anchor: anchor,
        animation: _controller.view,
        source: widget.source,
        child: widget.child,
      ),
    );
  }
}

/// A unified entrance to the anchor-point layer; retain the old API name, and the panel appearance is provided by the caller.
///
/// List menus use the same paint-only spring, blur and return-to-source renderer
/// as FlClashPopupBox. Adjacent tooltips and editor cards remain available through
/// overlapAnchor=false. Pass a context inside FlClashPopupSource for a snapshot
/// of the complete trigger and wait for its return before the selection resolves.
Future<T?> showGlassPopup<T>({
  required BuildContext context,
  BuildContext? sourceContext,
  Rect? placementAnchor,
  required Rect anchor,
  required Widget child,
  bool preferBelow = true,
  double verticalGap = 6,
  bool overlapAnchor = true,
  EdgeInsets screenPadding = const EdgeInsets.all(8),
  Duration transitionDuration = FlClashPopupMotion.openingDuration,
  Duration? reverseTransitionDuration,
  Curve curve = Curves.easeOutCubic,
  Curve reverseCurve = Curves.easeInCubic,
  Alignment? unfoldAlignment,
  GlassPopupHorizontalPlacement horizontalPlacement =
      GlassPopupHorizontalPlacement.edgeAlign,
  bool useRootNavigator = false,
  bool? requestFocus,
  Color? barrierColor,
  String? barrierLabel,
  RouteSettings? routeSettings,

  /// Set to true without playing the expansion/receipt animation – Instantly appear/ instantly disappear.
  /// For "system-level context menus" such as long-click message bubbles - the animation instead appears to be dragging.
  bool instant = false,
}) {
  final navigator = Navigator.of(context, rootNavigator: useRootNavigator);
  final capturedThemes = InheritedTheme.capture(
    from: context,
    to: navigator.context,
  );
  final source = FlClashPopupSource.captureOf(sourceContext);
  final route = GlassPopupRoute<T>(
    anchor: anchor,
    source: source,
    placementAnchor: placementAnchor,
    child: capturedThemes.wrap(child),
    preferBelow: preferBelow,
    verticalGap: verticalGap,
    overlapAnchor: overlapAnchor,
    screenPadding: screenPadding,
    animationDuration: MediaQuery.disableAnimationsOf(context)
        ? Duration.zero
        : transitionDuration,
    reverseAnimationDuration: MediaQuery.disableAnimationsOf(context)
        ? Duration.zero
        : reverseTransitionDuration ??
              FlClashPopupMotion.closingDurationFor(hasSource: source != null),
    curve: curve,
    reverseCurve: reverseCurve,
    explicitUnfoldAlignment: unfoldAlignment,
    horizontalPlacement: horizontalPlacement,
    instant: instant,
    requestFocus: requestFocus,
    barrierColor: barrierColor,
    barrierLabel:
        barrierLabel ??
        MaterialLocalizations.of(context).modalBarrierDismissLabel,
    settings: routeSettings,
  );
  final result = navigator.push<T>(route);
  unawaited(route.completed.whenComplete(() => source?.release()));
  return source == null ? result : route.completed.then((_) => result);
}

/// `showGlassPopup` Customize [PopupRoute] for internal use.
class GlassPopupRoute<T> extends PopupRoute<T> {
  GlassPopupRoute({
    required this.anchor,
    required this.child,
    this.source,
    this.placementAnchor,
    required this.preferBelow,
    required this.verticalGap,
    required this.overlapAnchor,
    required this.screenPadding,
    required this.animationDuration,
    required this.reverseAnimationDuration,
    required this.curve,
    required this.reverseCurve,
    required this.explicitUnfoldAlignment,
    required this.horizontalPlacement,
    required this.barrierLabel,
    required this.instant,
    this.barrierColor,
    super.settings,
    super.requestFocus,
  });

  final Rect anchor;
  final Widget child;
  final FlClashPopupSourceLease? source;
  final Rect? placementAnchor;
  final bool preferBelow;
  final double verticalGap;
  final bool overlapAnchor;
  final EdgeInsets screenPadding;
  final Duration animationDuration;
  final Duration reverseAnimationDuration;
  final Curve curve;
  final Curve reverseCurve;
  final Alignment? explicitUnfoldAlignment;
  final GlassPopupHorizontalPlacement horizontalPlacement;
  final bool instant;
  @override
  final Color? barrierColor;

  @override
  bool get barrierDismissible => true;

  @override
  final String barrierLabel;

  @override
  Duration get transitionDuration =>
      instant ? Duration.zero : animationDuration;

  @override
  Duration get reverseTransitionDuration =>
      instant ? Duration.zero : reverseAnimationDuration;

  @override
  bool didPop(T? result) {
    controller!.addStatusListener(_revealSourceAfterReturn);
    final value = controller!.value;
    controller!.reverseDuration = value <= 0
        ? reverseTransitionDuration
        : reverseTransitionDuration * (1 / value);
    final popped = super.didPop(result);
    if (controller!.isDismissed) {
      _revealSourceAfterReturn(AnimationStatus.dismissed);
    }
    return popped;
  }

  void _revealSourceAfterReturn(AnimationStatus status) {
    if (status != AnimationStatus.dismissed) return;
    source?.reveal();
    controller?.removeStatusListener(_revealSourceAfterReturn);
  }

  @override
  Widget buildPage(
    BuildContext context,
    Animation<double> animation,
    Animation<double> secondaryAnimation,
  ) {
    final mediaQuery = MediaQuery.of(context);
    final overlay = navigator?.overlay?.context.findRenderObject();
    final resolvedAnchor =
        source?.rectIn(overlay is RenderBox ? overlay : null) ?? anchor;
    // The key: here **Absolutely not**. set another layer `SafeArea`. The anchor is used.
    // `Overlay.context.findRenderObject()` Full-screen coordinates taken; safeArea will take the child node
    // The coordinate system is pressed into the "local coordinates in the safety zone", and then let `CustomSingleChildLayout` pup be popup.
    // By local coordinates – the result is popup The actual Y on the screen adds a whole section of notch / the height of the status bar
    // (iPhone on ~47px). Visually, "popps everywhere run down the distance."
    //
    // SafeArea is superfluous: [_GlassPopupLayoutDelegate] is already in usableTop
    // usableBottom is reduced in mediaPadding, popup will not be notch / bottom home indicator
    // Covered.
    return CustomSingleChildLayout(
      delegate: _GlassPopupLayoutDelegate(
        anchor: placementAnchor ?? resolvedAnchor,
        preferBelow: preferBelow,
        verticalGap: verticalGap,
        overlapAnchor: overlapAnchor,
        screenPadding: screenPadding,
        // Root overlays keep full-screen coordinates when the IME opens.
        mediaPadding: mediaQuery.padding + mediaQuery.viewInsets,
        textDirection: Directionality.of(context),
        explicitUnfoldAlignment: explicitUnfoldAlignment,
        horizontalPlacement: horizontalPlacement,
      ),
      child: instant
          ? child
          : FlClashPopupTransition(
              anchor: resolvedAnchor,
              animation: animation,
              source: source,
              child: child,
            ),
    );
  }

  /// Animations are already implemented inside [buildPage] close to the popup – it can be transmitted directly here.
  //Note: If you put another layer of transition here, it will cause the clip package to the entire page,
  /// clip rect becomes a relative screen calculation, and popup will pop up in an instant.
  @override
  Widget buildTransitions(
    BuildContext context,
    Animation<double> animation,
    Animation<double> secondaryAnimation,
    Widget child,
  ) {
    return child;
  }
}

class _GlassPopupLayoutDelegate extends SingleChildLayoutDelegate {
  _GlassPopupLayoutDelegate({
    required this.anchor,
    required this.preferBelow,
    required this.verticalGap,
    required this.overlapAnchor,
    required this.screenPadding,
    required this.mediaPadding,
    required this.textDirection,
    required this.explicitUnfoldAlignment,
    required this.horizontalPlacement,
  });

  final Rect anchor;
  final bool preferBelow;
  final double verticalGap;
  final bool overlapAnchor;
  final EdgeInsets screenPadding;
  final EdgeInsets mediaPadding;
  final TextDirection textDirection;
  final Alignment? explicitUnfoldAlignment;
  final GlassPopupHorizontalPlacement horizontalPlacement;

  @override
  BoxConstraints getConstraintsForChild(BoxConstraints constraints) {
    return BoxConstraints.loose(constraints.biggest)
        .deflate(screenPadding + mediaPadding);
  }

  @override
  Offset getPositionForChild(Size overlaySize, Size childSize) {
    final usableTop = screenPadding.top + mediaPadding.top;
    final usableBottom =
        overlaySize.height - screenPadding.bottom - mediaPadding.bottom;
    final usableLeft = screenPadding.left + mediaPadding.left;
    final usableRight =
        overlaySize.width - screenPadding.right - mediaPadding.right;

    final belowOrigin = overlapAnchor
        ? anchor.top
        : anchor.bottom + verticalGap;
    final aboveOrigin = overlapAnchor
        ? anchor.bottom
        : anchor.top - verticalGap;
    final spaceBelow = usableBottom - belowOrigin;
    final spaceAbove = aboveOrigin - usableTop;

    final placeBelow = preferBelow
        ? (spaceBelow >= childSize.height || spaceBelow >= spaceAbove)
        : !(spaceAbove >= childSize.height || spaceAbove >= spaceBelow);

    double y;
    if (placeBelow) {
      y = belowOrigin;
    } else {
      y = aboveOrigin - childSize.height;
    }
    final minY = usableTop;
    final maxY = usableBottom - childSize.height;
    if (maxY < minY) {
      y = minY;
    } else {
      y = y.clamp(minY, maxY);
    }

    double x;
    switch (horizontalPlacement) {
      case GlassPopupHorizontalPlacement.centerOnAnchor:
        // Central contact — popup midpoint alignment anchor center
        x = anchor.center.dx - childSize.width / 2;
      case GlassPopupHorizontalPlacement.centerOnScreen:
        // Center in the usable window, including a docked keyboard or an
        // asymmetric display cutout on a landscape tablet.
        x = (usableLeft + usableRight - childSize.width) / 2;
      case GlassPopupHorizontalPlacement.edgeAlign:
        // Default — anchor side alignment
        final anchorOnRight = anchor.center.dx > (usableLeft + usableRight) / 2;
        if (anchorOnRight) {
          x = anchor.right - childSize.width;
        } else {
          x = anchor.left;
        }
    }
    final minX = usableLeft;
    final maxX = usableRight - childSize.width;
    if (maxX < minX) {
      x = minX;
    } else {
      x = x.clamp(minX, maxX);
    }

    return Offset(x, y);
  }

  @override
  bool shouldRelayout(_GlassPopupLayoutDelegate oldDelegate) {
    return anchor != oldDelegate.anchor ||
        preferBelow != oldDelegate.preferBelow ||
        verticalGap != oldDelegate.verticalGap ||
        overlapAnchor != oldDelegate.overlapAnchor ||
        screenPadding != oldDelegate.screenPadding ||
        mediaPadding != oldDelegate.mediaPadding ||
        textDirection != oldDelegate.textDirection ||
        explicitUnfoldAlignment != oldDelegate.explicitUnfoldAlignment ||
        horizontalPlacement != oldDelegate.horizontalPlacement;
  }
}

/// Read the render object corresponding to the context that is still in the active tree.
///
/// When the page is switched, the state of the old page may still be mounted, but its Element has entered
//The inactive state. At this point, call `findRenderObject()` directly on the debug/profile device
/// trigger Flutter assertion, especially easy to occur in post-frame pop-up anchor point measurements.
bool isActiveBuildContext(BuildContext? context) {
  if (context == null || !context.mounted) {
    return false;
  }

  var active = true;
  assert(() {
    if (context is Element) {
      active = context.debugIsActive;
    }
    return true;
  }());
  return active;
}

RenderObject? findActiveRenderObject(BuildContext? context) {
  if (!isActiveBuildContext(context)) {
    return null;
  }
  final activeContext = context!;

  try {
    return activeContext.findRenderObject();
  } on FlutterError {
    // The element can be deactivated between the checks and the lookup while
    // a route transition is being committed. Treat it as not measurable.
    return null;
  }
}

/// Extract the anchor rectangle (overlay coordinate system) from [BuildContext] corresponding to [RenderBox].
//Make sure the widget has finished layout(`hasSize == true`) before calling.
Rect? glassPopupAnchorFromContext(BuildContext anchorContext) {
  if (!isActiveBuildContext(anchorContext)) {
    return null;
  }
  final overlayState = Overlay.maybeOf(anchorContext);
  final overlay = findActiveRenderObject(overlayState?.context) as RenderBox?;
  final anchorBox = findActiveRenderObject(anchorContext) as RenderBox?;
  if (overlay == null || anchorBox == null || !anchorBox.hasSize) {
    return null;
  }
  final topLeft = anchorBox.localToGlobal(Offset.zero, ancestor: overlay);
  final bottomRight = anchorBox.localToGlobal(
    anchorBox.size.bottomRight(Offset.zero),
    ancestor: overlay,
  );
  return Rect.fromPoints(topLeft, bottomRight);
}

/// The painted input material in a source's local coordinates. Helper/error
/// text stays on the page; [glassPopupInputLabelRects] captures floating labels
/// separately without enlarging this material or its anchor.
Rect? glassPopupInputContainerRect(
  BuildContext sourceContext,
  BuildContext? fieldContentContext,
) {
  if (fieldContentContext == null || !fieldContentContext.mounted) return null;
  final source = findActiveRenderObject(sourceContext);
  if (source is! RenderBox || !source.hasSize) return null;
  final container = InputDecorator.containerOf(fieldContentContext);
  if (container == null || !container.hasSize) return null;
  return (container.localToGlobal(Offset.zero) -
          source.localToGlobal(Offset.zero)) &
      container.size;
}

/// Floating labels can paint above an InputDecorator's container. Preserve
/// their transformed paint bounds without enlarging its material or anchor.
List<Rect> glassPopupInputLabelRects(
  BuildContext sourceContext,
  BuildContext? fieldContentContext,
) {
  if (fieldContentContext == null || !fieldContentContext.mounted) {
    return const [];
  }
  final source = findActiveRenderObject(sourceContext);
  if (source is! RenderBox || !source.hasSize) return const [];
  Element? decoratorElement;
  fieldContentContext.visitAncestorElements((element) {
    if (element.widget is InputDecorator) {
      decoratorElement = element;
      return false;
    }
    return true;
  });
  final decorator = decoratorElement?.widget;
  if (decorator is! InputDecorator) return const [];
  final decoration = decorator.decoration;
  RenderBox? label;
  void findLabel(Element element) {
    // A selected value may equal labelText; it is not the floating label.
    if (identical(element, fieldContentContext) || label != null) return;
    final widget = element.widget;
    if (identical(widget, decoration.label) ||
        (decoration.labelText != null &&
            widget is Text &&
            widget.data == decoration.labelText)) {
      final render = element.findRenderObject();
      if (render is RenderBox && render.hasSize) label = render;
      return;
    }
    element.visitChildren(findLabel);
  }

  decoratorElement!.visitChildren(findLabel);
  final box = label;
  if (box == null) return const [];
  return [
    MatrixUtils.transformRect(
      box.getTransformTo(source),
      box.paintBounds,
    ).inflate(1),
  ];
}

/// Construct a zero-width-high anchor rectangle from the global coordinate point (for contact pop-ups, such as long-squeezing message bubbles).
Rect? glassPopupAnchorFromGlobalPosition(
  BuildContext context,
  Offset globalPosition,
) {
  if (!isActiveBuildContext(context)) {
    return null;
  }
  final overlayState = Overlay.maybeOf(context);
  final overlay = findActiveRenderObject(overlayState?.context) as RenderBox?;
  if (overlay == null) return null;
  final local = overlay.globalToLocal(globalPosition);
  return Rect.fromLTWH(local.dx, local.dy, 0, 0);
}

/// Pack [GlassPopupOverlayContent] into an "OverlayEntry] popup -- one line
//The call will get a popup that covers the entire life cycle:
///- Transparent [Material] Ancestor (Avoid Subtree [Text] Fall Back to debug fallback Style: Yellow
/// Underlining + red waves);
///- [BackButtonListener] Take over the system to return (optional);
///- [DismissOverlayOnKeyboardHide] Handles "Soft keyboard when the return gesture is hit by IME,
/// Flutter A special path that does not receive "back" (optional);
///- [Positioned.fill] tap-outside (optional)
/// - [GlassPopupOverlayContent.playReverse] Retise the animation + [OverlayEntry.remove]
/// The cleanup timing (shared off Future anti-reheading).
///
/// Return to [OverlayGlassPopupHandle]:
///- `await handle.future` to get the return value of [dismiss] carried;
/// - `handle.dismiss([result])` Actively close (go [playReverse]);
/// - `handle.isOpen` Check if it is still being shown.
///
/// Why not go. [showGlassPopup] / [Navigator.push]: See [GlassPopupOverlayContent]
/// Documentation - push route when the soft keyboard is shot, adjust `setFirstFocus` to steal the TextField focus → IME
/// Collapse → Input field sinks → popup anchor is misplaced. Overlay is the only clean detour.
class OverlayGlassPopupHandle<T> {
  OverlayGlassPopupHandle._();

  final Completer<T?> _completer = Completer<T?>();
  final GlobalKey<GlassPopupOverlayContentState> _wrapperKey =
      GlobalKey<GlassPopupOverlayContentState>();
  OverlayEntry? _entry;
  ModalRoute<dynamic>? _route;
  _OverlayGlassPopupPopEntry? _popEntry;
  Future<void>? _dismissFuture;
  final _closed = Completer<void>();
  FlClashPopupSourceLease? _source;
  bool _keepOpenOnNextKeyboardHide = false;

  /// Wait for the return value carried by the syclip. Tap-outside / back / keyboard hide /
  /// resolve when the caller actively disped does not pass result) resolves to `null`.
  Future<T?> get future => _completer.future;

  /// Completes after the reverse animation and source restoration, including
  /// when another caller already requested dismissal.
  Future<void> get closed => _closed.future;

  ///popup is still hanging on overlay (not yet finished closing the animation + remove).
  bool get isOpen => _entry != null;

  /// Mark "Next This Time the Keyboard Hides Don't Turn on Popup" - Exemption is one-time. Typical usage: popup interior
  /// There is a search box, the user presses the "OK" on the soft keyboard to submit the active unfocus, IME will collapse, but we
  //I hope popup still has search results. The caller can open the flag before unfocus.
  ///
  //Internally by [showOverlayGlassPopup] On the [DismissOverlayOnKeyboardHide]
  /// With [_consumeKeepOpenForNextKeyboardHide] consumption, the consumption is reset, the next keyboard
  /// Hide (if the system returns the gesture first to turn off IME) will still turn off popup normally.
  void keepOpenOnNextKeyboardHide() {
    _keepOpenOnNextKeyboardHide = true;
  }

  bool _consumeKeepOpenForNextKeyboardHide() {
    if (_keepOpenOnNextKeyboardHide) {
      _keepOpenOnNextKeyboardHide = false;
      return true;
    }
    return false;
  }

  /// Actively close the popup. Repeated calls return the same Future, all waiting for the recess and source control recovery.
  ///
  //Time series: complete future (so that the await of [future] resolves immediately, UI Subsequent logic can be parallel
  /// Start) → await playReverse Walk to close the animation → Remove the entry from overlay.
  Future<void> dismiss([T? result]) =>
      _dismissFuture ??= _performDismiss(result);

  Future<void> _performDismiss(T? result) async {
    final popEntry = _popEntry;
    _popEntry = null;
    if (popEntry != null) {
      _route?.unregisterPopEntry(popEntry);
      popEntry.canPopNotifier.dispose();
    }
    _route = null;
    if (!_completer.isCompleted) {
      _completer.complete(result);
    }
    final wrapper = _wrapperKey.currentState;
    if (wrapper != null) {
      await wrapper.playReverse();
    }
    final entry = _entry;
    _entry = null;
    if (entry != null) {
      // Insertion and mounting are separate. A caller can dismiss in the same
      // frame as insert(), before the overlay has ever built this entry.
      entry.remove();
      entry.dispose();
    }
    _source?.release();
    _source = null;
    if (!_closed.isCompleted) _closed.complete();
  }
}

class _OverlayGlassPopupPopEntry extends PopEntry<Object?> {
  _OverlayGlassPopupPopEntry(this.dismiss);

  final VoidCallback dismiss;
  @override
  final ValueNotifier<bool> canPopNotifier = ValueNotifier(false);

  @override
  void onPopInvokedWithResult(bool didPop, Object? result) {
    // ModalRoute is iterating its entries during this callback. Unregister
    // after that iteration, just as a PopScope leaves through a widget rebuild.
    if (!didPop) scheduleMicrotask(dismiss);
  }
}

/// See the documentation for the [OverlayGlassPopupHandle] class.
OverlayGlassPopupHandle<T> showOverlayGlassPopup<T>({
  required BuildContext context,
  BuildContext? sourceContext,
  Rect? placementAnchor,
  required Rect anchor,
  required Widget Function(OverlayGlassPopupHandle<T> handle) builder,
  bool preferBelow = true,
  double verticalGap = 6,
  bool overlapAnchor = true,
  EdgeInsets screenPadding = const EdgeInsets.all(8),
  Alignment? unfoldAlignment,
  GlassPopupHorizontalPlacement horizontalPlacement =
      GlassPopupHorizontalPlacement.edgeAlign,
  Duration transitionDuration = FlClashPopupMotion.openingDuration,
  Duration? reverseTransitionDuration,
  Curve curve = Curves.easeOutCubic,
  Curve reverseCurve = Curves.easeInCubic,
  bool useRootOverlay = true,
  bool dismissOnTapOutside = true,
  bool dismissOnKeyboardHide = true,
  bool dismissOnBackButton = true,
}) {
  final handle = OverlayGlassPopupHandle<T>._()
    .._source = FlClashPopupSource.captureOf(sourceContext);
  final overlayState = Overlay.of(context, rootOverlay: useRootOverlay);
  final route = ModalRoute.of(context);

  final entry = OverlayEntry(
    builder: (overlayContext) {
      Widget tree = Material(
        type: MaterialType.transparency,
        child: Stack(
          children: [
            if (dismissOnTapOutside)
              Positioned.fill(
                child: GestureDetector(
                  behavior: HitTestBehavior.opaque,
                  onTap: () => unawaited(handle.dismiss()),
                ),
              ),
            GlassPopupOverlayContent(
              key: handle._wrapperKey,
              anchor: anchor,
              source: handle._source,
              placementAnchor: placementAnchor,
              preferBelow: preferBelow,
              verticalGap: verticalGap,
              overlapAnchor: overlapAnchor,
              screenPadding: screenPadding,
              unfoldAlignment: unfoldAlignment,
              horizontalPlacement: horizontalPlacement,
              duration: MediaQuery.disableAnimationsOf(overlayContext)
                  ? Duration.zero
                  : transitionDuration,
              reverseDuration: reverseTransitionDuration,
              curve: curve,
              reverseCurve: reverseCurve,
              child: builder(handle),
            ),
          ],
        ),
      );
      if (dismissOnKeyboardHide) {
        tree = DismissOverlayOnKeyboardHide(
          // When there is a search box in the popup, the caller presses the soft keyboard to "determine" and call it first.
          // [OverlayGlassPopupHandle.keepOpenOnNextKeyboardHide] And then unfocus,
          // This time, the IME collapse will be "consumption exemption" here, popup is left to be seen.
          shouldDismissOnKeyboardHide: () =>
              !handle._consumeKeepOpenForNextKeyboardHide(),
          onKeyboardHide: () => unawaited(handle.dismiss()),
          child: tree,
        );
      }
      // Navigator-only hosts still use the route's PopEntry below. The
      // Router dispatcher is optional, and preserves topmost-popup priority
      // when this popup is hosted by MaterialApp.router.
      if (dismissOnBackButton && Router.maybeOf(context) != null) {
        tree = BackButtonListener(
          onBackButtonPressed: () async {
            unawaited(handle.dismiss());
            return true;
          },
          child: tree,
        );
      }
      return tree;
    },
  );

  handle._entry = entry;
  overlayState.insert(entry);
  if (dismissOnBackButton && route != null) {
    // Use the same route registration as PopScope. A root OverlayEntry has
    // no ModalRoute ancestor, and local history alone does not update Android's
    // predictive-back disposition. This neither pushes a route nor steals focus.
    final popEntry = _OverlayGlassPopupPopEntry(
      () => unawaited(handle.dismiss()),
    );
    handle._route = route;
    handle._popEntry = popEntry;
    route.registerPopEntry(popEntry);
  }
  return handle;
}

/// List the bottom inset of [MediaQuery.viewInsetsOf]. When the keyboard is changed from visible to invisible (typical scenario:
/// Android The system returns the gesture that is first eaten by the platform in the keyboard play state, and only the key disk does not reach Flutter.
/// popup stay in place; there is also home/external application cut) to adjust once [onKeyboardHide].
///
/// Usage: Hang in OverlayEntry to wrap up the popup content. In this way, the system can return once and can put the keyboard and
///popup together, in line with the "input box focusing + popup open → return → nothing" intuition.
class DismissOverlayOnKeyboardHide extends StatefulWidget {
  const DismissOverlayOnKeyboardHide({
    super.key,
    required this.onKeyboardHide,
    required this.child,
    this.shouldDismissOnKeyboardHide,
  });

  final VoidCallback onKeyboardHide;
  final Widget child;

  /// Optional predicates. Returns `false` when the keyboard is hidden does not trigger [onKeyboardHide], but `_firedOnce`
  /// Still marked as triggered – that is, the "this time exemption" is to hide the entire keyboard from the past, rather than
  /// Delay the next keyboard to stop the trigger.
  ///
  //Typical usage: popup embeds the search box, and if you want to keep popup by pressing the soft keyboard to "determine" the active unfocus;
  /// Open the one-time exemption flag bit in advance by the caller, and here you will read `false` and skip this spect.
  final bool Function()? shouldDismissOnKeyboardHide;

  @override
  State<DismissOverlayOnKeyboardHide> createState() =>
      _DismissOverlayOnKeyboardHideState();
}

class _DismissOverlayOnKeyboardHideState
    extends State<DismissOverlayOnKeyboardHide> {
  /// to see peak as "the keyboard is really bounced", the minimum height; <50dp is usually a nav bar/gesture
  //A fixed inset such as a gutter is not a keyboard.
  static const double _kKeyboardPeakMinimum = 50.0;

  /// The largest viewInsets.bottom has been seen. Keyboard height may be associated with keyboard type (text/emoji/voice)
  ///Change, we only use "the highest value that has ever been reached" as a peak, to avoid changing the layout when the wrong trigger to close.
  double _peakInset = 0;
  bool _firedOnce = false;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    final bottomInset = MediaQuery.viewInsetsOf(context).bottom;
    // The keyboard is never played (or has been completely closed). peak/firedOnce Re-established. Otherwise, the user opens the popup.
    // → Keyboard bomb once collapsed → _fired once Stopped at true → After that the keyboard bounced and then put it away again,
    // This widget will no longer trigger the syclid, and Overlay looks "exempted the wrong time".
    if (bottomInset <= 0) {
      _peakInset = 0;
      _firedOnce = false;
      return;
    }
    if (bottomInset > _peakInset) {
      _peakInset = bottomInset;
    }
    // Key timing: Android of IME hide is animated (~250ms), if waiting viewInsets.bottom
    // All fall to 0 and then trigger popup, popup reverse animation (220ms) will be ranked in the IME animation
    // After running, the user sees the delay ≈ 250+220 ms, popup Caton obvious. Change to "Starting the Stand"
    // Moments (falling from peak ≥ 10%) trigger popup reverse animation parallel run – this is the IME animation
    // At the end of the run, the popup disappears almost at the same time.
    //
    // The threshold is 10% instead of a fixed pixel because PJD110/ColorOS's viewPadding In a calm state.
    // There will also be sub-pixel shake (see composer-keyboard-debug-rig notes), percentage threshold
    // More robust noise; peak must ≥ 50dp further guarantee that the real keyboard has been bounced.
    if (!_firedOnce &&
        _peakInset > _kKeyboardPeakMinimum &&
        bottomInset < _peakInset * 0.9) {
      _firedOnce = true;
      // Exempt this keyboard hidden: the predicate returns false and skips the entire swaster path, _firedOnce
      // Keep true until the next time the keyboard is reset from scratch.
      if (widget.shouldDismissOnKeyboardHide?.call() == false) {
        return;
      }
      // Can not synchronize callback in didChangeDependencies - callback may be setState,
      // This frame is building. Delayed to the next frame.
      WidgetsBinding.instance.addPostFrameCallback((_) {
        if (mounted) widget.onKeyboardHide();
      });
    }
  }

  @override
  Widget build(BuildContext context) => widget.child;
}
