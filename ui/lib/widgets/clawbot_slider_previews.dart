import 'package:flutter/material.dart';
import 'package:flutter/widget_previews.dart';

import 'flclash/liquid_glass.dart';
import 'flclash/liquid_glass_preview_frame.dart';
import 'clawbot_slider.dart';

@Preview(name: 'ClawBot value slider · light', size: Size(390, 260))
Widget clawbotSliderLightPreview() => const _SliderPreview();

@Preview(name: 'ClawBot value slider · dark', size: Size(390, 260))
Widget clawbotSliderDarkPreview() => const _SliderPreview(dark: true);

@Preview(name: 'ClawBot value slider · glass · light', size: Size(390, 320))
Widget clawbotSliderGlassLightPreview() => const _SliderPreview(glass: true);

@Preview(name: 'ClawBot value slider · glass · dark', size: Size(390, 320))
Widget clawbotSliderGlassDarkPreview() =>
    const _SliderPreview(dark: true, glass: true);

class _SliderPreview extends StatefulWidget {
  const _SliderPreview({this.dark = false, this.glass = false});

  final bool dark;
  final bool glass;

  @override
  State<_SliderPreview> createState() => _SliderPreviewState();
}

class _SliderPreviewState extends State<_SliderPreview> {
  double _blur = 10;
  double _size = 16;

  @override
  Widget build(BuildContext context) => LiquidGlassPreviewFrame(
    dark: widget.dark,
    glass: widget.glass,
    quality: LiquidGlassQuality.ultra,
    builder: (context) => Padding(
      padding: const EdgeInsets.all(24),
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text('Background softening · ${_blur.toStringAsFixed(2)}'),
          const SizedBox(height: 8),
          ClawBotSlider(
            value: _blur,
            min: 0,
            max: 24,
            semanticLabel: 'Background Blur',
            semanticFormatterCallback: (value) => value.toStringAsFixed(2),
            onChanged: (value) => setState(() => _blur = value),
          ),
          const SizedBox(height: 16),
          Text('Chat code · ${_size.toStringAsFixed(1)} sp'),
          const SizedBox(height: 8),
          ClawBotSlider(
            value: _size,
            min: 12,
            max: 22,
            semanticLabel: 'Chat number',
            semanticFormatterCallback: (value) =>
                '${value.toStringAsFixed(1)}sp',
            onChanged: (value) => setState(() => _size = value),
          ),
        ],
      ),
    ),
  );
}
