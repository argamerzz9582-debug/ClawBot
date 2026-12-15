import 'package:flutter/material.dart';
import 'package:flutter_svg/flutter_svg.dart';
import 'package:ui/services/model_vendor_catalog.dart';
import 'package:ui/theme/theme_context.dart';

/// Model manufacturer icon.
///
/// Color brand icon direct rendering; monochrome icon coloring by the subject text color; [vendor] is empty (unrecognized manufacturer)
/// Displays a generic place-in-place icon. [disabled] reduces transparency as a whole.
class ProviderVendorIcon extends StatelessWidget {
  const ProviderVendorIcon({
    super.key,
    required this.vendor,
    this.size = 16,
    this.disabled = false,
    this.monochromeColor,
    this.forceMonochrome = false,
  });

  final ModelVendorInfo? vendor;
  final double size;
  final bool disabled;

  /// Coloring of monochrome icons and place-in-place icons; default to the subject sub-text color.
  final Color? monochromeColor;

  /// When set to true, even if the brand icon itself is colored, it is forced to be colored by [monochromeColor].
  /// For scenes that require icons to be incorporated into the theme color (such as the Model Selection button in the input box).
  final bool forceMonochrome;

  @override
  Widget build(BuildContext context) {
    final palette = context.clawbotPalette;
    final tint = monochromeColor ?? palette.textSecondary;
    final resolved = vendor;

    Widget icon;
    if (resolved == null) {
      icon = Icon(Icons.auto_awesome_rounded, size: size, color: tint);
    } else {
      final shouldTint = forceMonochrome || resolved.iconIsMonochrome;
      icon = SvgPicture.asset(
        resolved.iconAsset,
        width: size,
        height: size,
        colorFilter: shouldTint
            ? ColorFilter.mode(tint, BlendMode.srcIn)
            : null,
      );
    }
    if (disabled) {
      icon = Opacity(opacity: 0.45, child: icon);
    }
    return SizedBox(width: size, height: size, child: Center(child: icon));
  }
}
