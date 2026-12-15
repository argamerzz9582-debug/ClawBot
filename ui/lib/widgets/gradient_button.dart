import 'package:flutter/material.dart';
import 'package:ui/theme/theme_context.dart';

/// Legacy button API rendered with the app's solid action surface.
class GradientButton extends StatelessWidget {
  /// Button text
  final String text;

  /// Button width
  final double width;

  //The button height.
  final double height;

  /// Click on the event callback
  final VoidCallback? onTap;

  /// Text style, if not provided, use the default style
  final TextStyle? textStyle;

  /// Round radius
  final double borderRadius;

  /// Whether enabled (gray is displayed when disabled)
  final bool enabled;

  /// After the text icon (optional)
  final Widget? trailingIcon;

  //The distance between text and icons
  final double iconSpacing;

  const GradientButton({
    super.key,
    required this.text,
    required this.onTap,
    this.width = 166,
    this.height = 44,
    this.textStyle,
    this.borderRadius = 14,
    this.enabled = true,
    this.trailingIcon,
    this.iconSpacing = 4,
  });

  @override
  Widget build(BuildContext context) {
    final palette = context.clawbotPalette;
    final active = enabled && onTap != null;
    final fill = active ? palette.accentPrimary : palette.surfaceElevated;
    final foreground = active
        ? Theme.of(context).colorScheme.onPrimary
        : palette.textTertiary;
    return Material(
      color: Colors.transparent,
      child: Ink(
        decoration: ShapeDecoration(
          color: fill,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.all(Radius.circular(borderRadius)),
          ),
        ),
        child: InkWell(
          borderRadius: BorderRadius.circular(borderRadius), // Corrugated and rounded angles consistent
          onTap: enabled ? onTap : null,
          child: SizedBox(
            width: width,
            height: height,
            child: Row(
              mainAxisSize: MainAxisSize.max,
              mainAxisAlignment: MainAxisAlignment.center,
              crossAxisAlignment: CrossAxisAlignment.center,
              children: [
                Flexible(
                  child: Text(
                    text,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    textAlign: TextAlign.center,
                    style:
                        textStyle ??
                        TextStyle(
                          color: foreground,
                          fontSize: 15,
                          fontWeight: FontWeight.w500,
                          height: 1.5,
                          letterSpacing: 0.5,
                        ),
                  ),
                ),
                if (trailingIcon != null) ...[
                  SizedBox(width: iconSpacing),
                  IconTheme(
                    data: IconThemeData(color: foreground),
                    child: trailingIcon!,
                  ),
                ],
              ],
            ),
          ),
        ),
      ),
    );
  }
}
