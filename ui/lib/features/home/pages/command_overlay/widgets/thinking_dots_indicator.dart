import 'package:flutter/material.dart';

/// Floating three-point animation components in thinking
/// Used to replace "ClawBot is thinking..." text, showing a more concise loading state
class ThinkingDotsIndicator extends StatefulWidget {
  //The color of the point.
  final Color dotColor;
  
  //The size of the point.
  final double dotSize;
  
  //The distance between the points.
  final double spacing;

  const ThinkingDotsIndicator({
    super.key,
    this.dotColor = const Color(0xFF999999),
    this.dotSize = 8.0,
    this.spacing = 4.0,
  });

  @override
  State<ThinkingDotsIndicator> createState() => _ThinkingDotsIndicatorState();
}

class _ThinkingDotsIndicatorState extends State<ThinkingDotsIndicator>
    with TickerProviderStateMixin {
  late List<AnimationController> _controllers;
  late List<Animation<double>> _animations;

  @override
  void initState() {
    super.initState();
    _initAnimations();
  }

  void _initAnimations() {
    _controllers = List.generate(
      3,
      (index) => AnimationController(
        vsync: this,
        duration: const Duration(milliseconds: 600),
      ),
    );

    _animations = _controllers.map((controller) {
      return Tween<double>(begin: 0.0, end: 1.0).animate(
        CurvedAnimation(
          parent: controller,
          curve: Curves.easeInOut,
        ),
      );
    }).toList();

    // Start the animation in turn to form a wave effect
    for (int i = 0; i < _controllers.length; i++) {
      Future.delayed(Duration(milliseconds: i * 150), () {
        if (mounted) {
          _controllers[i].repeat(reverse: true);
        }
      });
    }
  }

  @override
  void dispose() {
    for (var controller in _controllers) {
      controller.dispose();
    }
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      mainAxisAlignment: MainAxisAlignment.center,
      children: List.generate(3, (index) {
        return AnimatedBuilder(
          animation: _animations[index],
          builder: (context, child) {
            return Container(
              margin: EdgeInsets.symmetric(horizontal: widget.spacing / 2),
              child: Transform.translate(
                offset: Offset(0, -4 * _animations[index].value),
                child: Container(
                  width: widget.dotSize,
                  height: widget.dotSize,
                  decoration: BoxDecoration(
                    color: widget.dotColor.withValues(
                      alpha: 0.4 + 0.6 * _animations[index].value,
                    ),
                    shape: BoxShape.circle,
                  ),
                ),
              ),
            );
          },
        );
      }),
    );
  }
}

