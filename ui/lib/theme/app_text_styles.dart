import 'package:flutter/material.dart';

/// Apply text styling system - based on Figma design token
class AppTextStyles {
  // Use the platform's native Latin face and fall back only for CJK glyphs.
  static const String? fontFamily = null;
  static const List<String> fontFamilyFallback = <String>[
    'PingFang SC',
    'Hiragino Sans GB',
    'Microsoft YaHei',
    'Noto Sans CJK SC',
    'sans-serif',
  ];

  // font size
  static const double fontSizeH1 = 30.0;
  static const double fontSizeH2 = 20.0;
  static const double fontSizeH3 = 16.0;

  static const double fontSizeMain = 14.0;
  static const double fontSizeSmall = 12.0;

  static const double fontSizeTip = 10.0;

  // Text-high
  static const double lineHeightH1 = 1.7;
  static const double lineHeightH2 = 1.5;
  static const double lineHeightH3 = 1.0;

  // Text thickness
  static const FontWeight fontWeightRegular = FontWeight.w400;
  static const FontWeight fontWeightMedium = FontWeight.w500;
  static const FontWeight fontWeightSemiBold = FontWeight.w600;

  // Text gap
  static const double letterSpacingNormal = 0.0;
  static const double letterSpacingMedium = 0.39;
  static const double letterSpacingWide = 0.5;

  // Category: Title styles
  // static const TextStyle h1 = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 28,
  //   fontWeight: FontWeight.w500,
  //   color: AppColors.text90,
  //   height: 1.5,
  // );

  // static const TextStyle h2 = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 20,
  //   fontWeight: FontWeight.w600,
  //   color: AppColors.text90,
  //   height: 1.7,
  //   letterSpacing: 0.5,
  // );

  // static const TextStyle h3 = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 17,
  //   fontWeight: FontWeight.w400,
  //   color: AppColors.text90,
  //   height: 1.7,
  //   letterSpacing: 0.50,
  // );

  // static const TextStyle h4 = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 10,
  //   fontWeight: FontWeight.w400,
  //   color: AppColors.text90,
  //   height: 1.7,
  //   letterSpacing: 0.39,
  // );

  // // The text style
  // static const TextStyle body1 = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 16,
  //   fontWeight: FontWeight.w400,
  //   color: AppColors.text90,
  //   height: 1.5,
  // );

  // static const TextStyle body2 = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 14,
  //   fontWeight: FontWeight.w400,
  //   color: AppColors.text90,
  //   height: 1.5,
  //   letterSpacing: 0.39,
  // );

  // static const TextStyle body3 = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 12,
  //   fontWeight: FontWeight.w400,
  //   color: AppColors.text90,
  //   height: 1.5,
  //   letterSpacing: 0.50,
  // );

  // // Label style
  // static const TextStyle label1 = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 12,
  //   fontWeight: FontWeight.w400,
  //   color: AppColors.text50,
  //   height: 1.0,
  //   letterSpacing: 0.50,
  // );

  // static const TextStyle label2 = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 12,
  //   fontWeight: FontWeight.w400,
  //   color: AppColors.buttonText100,
  //   height: 1.0,
  //   letterSpacing: 0.50,
  // );

  // // button text style
  // static const TextStyle buttonLarge = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 16,
  //   fontWeight: FontWeight.w500,
  //   color: AppColors.buttonText100,
  //   height: 1.5,
  //   letterSpacing: 0.50,
  // );

  // static const TextStyle buttonMedium = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 14,
  //   fontWeight: FontWeight.w500,
  //   color: AppColors.buttonText100,
  //   height: 1.5,
  // );

  // static const TextStyle buttonSmall = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 12,
  //   fontWeight: FontWeight.w500,
  //   color: AppColors.buttonText100,
  //   height: 1.5,
  // );

  // // Special style
  // static const TextStyle caption = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 12,
  //   fontWeight: FontWeight.w400,
  //   color: AppColors.text50,
  //   height: 1.4,
  // );

  // static const TextStyle overline = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 10,
  //   fontWeight: FontWeight.w400,
  //   color: AppColors.text50,
  //   height: 1.6,
  //   letterSpacing: 0.5,
  // );

  // // Link style
  // static const TextStyle link = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 14,
  //   fontWeight: FontWeight.w400,
  //   color: AppColors.linkBlue,
  //   height: 1.5,
  //   decoration: TextDecoration.underline,
  // );

  // // Brand color text
  // static const TextStyle brandText = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 12,
  //   fontWeight: FontWeight.w600,
  //   color: AppColors.primaryBlue,
  //   height: 1.7,
  // );

  // // Error message text
  // static const TextStyle error = TextStyle(
  //   fontFamily: fontFamily,
  //   fontSize: 12,
  //   fontWeight: FontWeight.w400,
  //   color: AppColors.alertRed,
  //   height: 1.5,
  // );
}
