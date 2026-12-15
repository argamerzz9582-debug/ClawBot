import 'package:flutter/material.dart';
import 'package:ui/theme/clawbot_theme_palette.dart';

extension ClawBotThemeContext on BuildContext {
  ClawBotThemePalette get clawbotPalette =>
      Theme.of(this).extension<ClawBotThemePalette>() ??
      (Theme.of(this).brightness == Brightness.dark
          ? ClawBotThemePalette.dark
          : ClawBotThemePalette.light);

  bool get isDarkTheme => Theme.of(this).brightness == Brightness.dark;

  TextStyle get clawbotInputTextStyle =>
      TextStyle(color: clawbotPalette.textPrimary, fontSize: 13);
}
