import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_svg/flutter_svg.dart';
import 'tag_chip.dart';
import 'package:ui/theme/app_colors.dart';

class AppTag {
  final String id;              // Unique identifiers such as 'all' / package name / Custom key
  final String label;           // Show names such as 'All', 'Aid'
  final int count;              // Counting
  final IconData? icon;         // Optional: Built-in icon
  final String? svgPath;        // Optional: SVG icon path
  final Color? iconBgColor;     // Icon round color
  final Color? iconColor;       // Icon color (for IconData)
  final ImageProvider? appIconProvider; // Optional: ImageProvider for application icons

  const AppTag({
    required this.id,
    required this.label,
    this.count = 0,
    this.icon,
    this.svgPath,
    this.iconBgColor,
    this.iconColor,
    this.appIconProvider,
  });
  
  AppTag copyWith({
    String? id,
    String? label,
    int? count,
    IconData? icon,
    String? svgPath,
    Color? iconBgColor,
    Color? iconColor,
    ImageProvider? appIconProvider,
  }) {
    return AppTag(
      id: id ?? this.id,
      label: label ?? this.label,
      count: count ?? this.count,
      icon: icon ?? this.icon,
      svgPath: svgPath ?? this.svgPath,
      iconBgColor: iconBgColor ?? this.iconBgColor,
      iconColor: iconColor ?? this.iconColor,
      appIconProvider: appIconProvider ?? this.appIconProvider,
    );
  }
}

class TagSection extends StatefulWidget {
  final List<AppTag> items;
  final String? selectedId;
  final ValueChanged<String>? onSelected;
  // Multi-selection mode: selectedIds + onSelectionChanged is available for enablement, reserved for medial compatibility
  final Set<String>? selectedIds;
  final void Function(Set<String>, String)? onSelectionChanged;

  // Maximum number of rows shown in folding mode
  final int maxCollapsedRows;

  // Individual capsule height (for calculating folding height)
  final double chipHeight;

  const TagSection({
    Key? key,
    required this.items,
    this.selectedId,
    this.onSelected,
    this.selectedIds,
    this.onSelectionChanged,
    this.maxCollapsedRows = 1,
    this.chipHeight = 24,
  }) : super(key: key);

  @override
  State<TagSection> createState() => _TagSectionState();
}

class _TagSectionState extends State<TagSection> with TickerProviderStateMixin {
  final GlobalKey _measuredWrapKey = GlobalKey(); // For measurement
  bool _showToggle = false;                      // Do you need to open the button?
  bool _expanded = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _measure());
  }

  @override
  void didUpdateWidget(covariant TagSection oldWidget) {
    super.didUpdateWidget(oldWidget);
    WidgetsBinding.instance.addPostFrameCallback((_) => _measure());
  }

  void _measure() {
    final render = _measuredWrapKey.currentContext?.findRenderObject() as RenderBox?;
    if (render != null) {
      const double runSpacing = 4;
      final fullH = render.size.height;
      final collapsedH = widget.chipHeight * widget.maxCollapsedRows
          + runSpacing * (widget.maxCollapsedRows - 1);
      final needsToggle = fullH > collapsedH + 2;// 2px tolerance
      if (needsToggle != _showToggle) {
        setState(() { _showToggle = needsToggle; });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    const double spacing = 5;
    const double runSpacing = 4;
    final collapsedHeight = widget.chipHeight * widget.maxCollapsedRows
        + runSpacing * (widget.maxCollapsedRows - 1);

    final chips = widget.items.map((t) {
      final bool selected = widget.selectedIds != null
          ? (widget.selectedIds!.contains(t.id))
          : t.id == widget.selectedId;
      return GestureDetector(
        onTap: () {
          // Multiple-choice priorities, second-choice
          if (widget.selectedIds != null && widget.onSelectionChanged != null) {
            final next = Set<String>.from(widget.selectedIds!);
            if (next.contains(t.id)) {
              next.remove(t.id);
            } else {
              next.add(t.id);
            }
            widget.onSelectionChanged!(next, t.id);
          } else if (widget.onSelected != null) {
            widget.onSelected!(t.id);
          }
        },
        child: TagChip(
          title: '${t.label}' + (selected ? ' ${t.count}' : ''),
          iconPath: t.icon ?? Icons.label,
          svgPath: t.svgPath,
          appIconProvider: t.appIconProvider,
          selected: selected,
        ),
      );
    }).toList();

    return Stack(
      children: [
        // Offline measurement of full Wrap height
        Offstage(
          child: Wrap(
            key: _measuredWrapKey,
            spacing: spacing,
            runSpacing: runSpacing,
            children: chips,
          ),
        ),
        // Really visible area.
        Container(
          padding: EdgeInsets.zero,
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded( // Replace Expanded to allow the tag area to occupy the remaining space
                child: AnimatedSize(
                  duration: const Duration(milliseconds: 200),
                  curve: Curves.easeInOut,
                  alignment: Alignment.topCenter,
                  child: ClipRect(
                    child: ConstrainedBox(
                      constraints: _expanded
                          ? const BoxConstraints()
                          : BoxConstraints(maxHeight: collapsedHeight),
                      child: Wrap(
                        spacing: spacing,
                        runSpacing: runSpacing,
                        children: chips,
                      ),
                    ),
                  ),
                ),
              ),
              // The expansion button is fixed to the right.
              if (_showToggle) ...[
                GestureDetector(
                  behavior: HitTestBehavior.opaque,
                  onTap: () => setState(() => _expanded = !_expanded),
                  child: Container(
                    height: widget.chipHeight, // Highly aligned with the chip
                    alignment: Alignment.center,
                    padding: const EdgeInsets.only(left: 2),
                    child: SizedBox(
                      height: 18,
                      width: 18,
                      child: SvgPicture.asset(
                        _expanded ? 'assets/common/chevron-up.svg' : 'assets/common/chevron-down.svg',
                        width: 18,
                        height: 18,
                        color: AppColors.iconPrimary,
                      ),
                    )
                  ),
                ),
              ],
            ],
          ),
        ),
      ],
    );
  }
}