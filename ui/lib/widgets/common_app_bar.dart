import 'package:flutter/material.dart';
import 'package:lucide_icons_flutter/lucide_icons.dart';
import 'package:ui/core/router/go_router_manager.dart';
import 'package:ui/l10n/l10n.dart';
import 'package:ui/theme/theme_context.dart';
import 'package:ui/widgets/ai_generated_badge.dart';
import 'package:ui/widgets/clawbot_circle_button.dart';
import 'package:ui/widgets/clawbot_adaptive_layout.dart';

/// Universal AppBar Components
///
/// Unify the top navigation bar style of the in-app page with support for multiple display modes:
///- Simple return mode: only the return button is displayed
///- Title Mode: Displays the centerhead + return button
///- with AI Tag Mode: Title + AI Tag + Back button
///- Full mode: Title + AI Tag + Back button + Right Action
class CommonAppBar extends StatelessWidget implements PreferredSizeWidget {
  /// Title text (optional, no transmission does not show the title area)
  final String? title;

  //Custom title area (priority higher than title)
  final Widget? titleWidget;

  /// Whether the AI generates the label is displayed (effective only when there is a title)
  final bool showAiBadge;

  /// Return button click callback (default to GoRouterManager.pop())
  final VoidCallback? onBackPressed;

  /// Right operating area (optional)
  final Widget? trailing;

  /// The right side of the operation list (priority higher than trailing)
  final List<Widget>? actions;

  /// Whether the default return button appears
  final bool showLeading;

  //Customize the left area
  final Widget? leading;

  /// Width of the left area
  final double? leadingWidth;

  /// Back to icon color
  final Color? backIconColor;

  /// Title text style (optional, default value)
  final TextStyle? titleStyle;

  //The AppBar Height
  final double height;

  /// Background color
  final Color? backgroundColor;

  /// Whether to use as Scaffold.appBar
  final bool primary;

  //The title is in the middle.
  final bool centerTitle;

  const CommonAppBar({
    super.key,
    this.title,
    this.titleWidget,
    this.showAiBadge = false,
    this.onBackPressed,
    this.trailing,
    this.actions,
    this.showLeading = true,
    this.leading,
    this.leadingWidth,
    this.backIconColor,
    this.titleStyle,
    this.height = 64,
    this.backgroundColor,
    this.primary = false,
    this.centerTitle = true,
  });

  @override
  Size get preferredSize => Size.fromHeight(height);

  @override
  Widget build(BuildContext context) {
    final palette = context.clawbotPalette;
    final resolvedTitleColor = titleStyle?.color ?? palette.textPrimary;
    final resolvedBackIconColor = backIconColor ?? resolvedTitleColor;
    final resolvedBackgroundColor =
        backgroundColor ?? Theme.of(context).appBarTheme.backgroundColor;
    final resolvedLeading =
        leading ??
        (showLeading
            ? Center(
                child: ClawBotCircleButton(
                  icon: LucideIcons.chevronLeft,
                  tooltip: MaterialLocalizations.of(context).backButtonTooltip,
                  onPressed: onBackPressed ?? () => GoRouterManager.pop(),
                  foregroundColor: resolvedBackIconColor,
                  size: height < 56 ? 36 : 40,
                ),
              )
            : null);

    final resolvedActions = actions ?? (trailing == null ? null : [trailing!]);

    return ClawBotContentWidth(
      child: AppBar(
        // Elastic controls may paint below the toolbar while being pulled.
        clipBehavior: Clip.none,
        primary: primary,
        automaticallyImplyLeading: false,
        toolbarHeight: height,
        backgroundColor: resolvedBackgroundColor,
        elevation: 0,
        scrolledUnderElevation: 0,
        surfaceTintColor: resolvedBackgroundColor,
        shadowColor: Colors.transparent,
        leadingWidth: resolvedLeading == null
            ? leadingWidth
            : leadingWidth ?? 72,
        leading: resolvedLeading,
        centerTitle: centerTitle,
        title:
            titleWidget ??
            (title == null
                ? null
                : Column(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Text(
                        context.trLegacy(title!),
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style:
                            titleStyle ??
                            TextStyle(
                              fontSize: 17,
                              fontWeight: FontWeight.w600,
                              color: palette.textPrimary,
                            ),
                      ),
                      if (showAiBadge) const AiGeneratedBadge(),
                    ],
                  )),
        actions: resolvedActions,
      ),
    );
  }
}
