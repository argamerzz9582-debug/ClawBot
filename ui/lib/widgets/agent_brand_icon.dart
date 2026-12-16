import 'package:flutter/material.dart';
import 'package:flutter_svg/flutter_svg.dart';
import 'package:ui/services/agent_avatar_service.dart';
import 'package:ui/theme/theme_context.dart';
import 'package:ui/widgets/agent_avatar.dart';

/// ACP Agent Brand icon.
///
/// Known Agents (including deactivated agents in history sessions) use their respective brand icons.
/// Na uses a fixed character avatar. ClawBot uses the editable AgentAvatarService.
//Let the avatar selector affect both the top of the ACP, the running head, and the old compatible card; unrecognized Custom Agent
/// Back to the default robot icon [Icons.smart_toy_outlined].
class AgentBrandIcon extends StatelessWidget {
  const AgentBrandIcon({
    super.key,
    required this.agentId,
    this.size = 20,
    this.fallbackColor,
    this.tint,
    this.avatarBackgroundColor,
  });

  /// [AcpAgentProfile.id] (e.g. `codex-acp`, `kimi-code-acp`).
  final String agentId;

  /// Icon drawing size.
  final double size;

  /// The coloring of the fallback icon (customized agent); the default is the main color of the theme.
  final Color? fallbackColor;

  /// Optional uniform coloring. Menus, etc. need to be used when expressing the selected state; the color of the brand is retained when not provided.
  final Color? tint;

  /// Optional solid backing for the default ClawBot artwork, e.g. home rows.
  /// Custom images retain their original colors.
  final Color? avatarBackgroundColor;

  static const Map<String, _AgentBrand> _brands = {
    'clawbot-acp': _AgentBrand(
      AgentAvatarService.defaultAvatarAsset,
      presentation: _AgentBrandPresentation.avatar,
    ),
    'codex-acp': _AgentBrand('assets/agents/codex.svg'),
    'codex-remote': _AgentBrand('assets/agents/codex.svg'),
    'kimi-code-acp': _AgentBrand(
      'assets/provider_icons/moonshot.svg',
      brandColor: Color(0xFF1783FF),
    ),
    'claude-code-acp': _AgentBrand(
      'assets/agents/claude_code.svg',
      brandColor: Color(0xFFD97757),
    ),
    'opencode-acp': _AgentBrand('assets/agents/opencode.svg'),
    'antigravity-acp': _AgentBrand('assets/provider_icons/google.svg'),
    'antigravity-acp': _AgentBrand('assets/provider_icons/google.svg'),
    // Historical conversations retain the retired Agent's visual identity.
    'deepseek-harness-acp': _AgentBrand(
      'assets/provider_icons/deepseek.svg',
      brandColor: Color(0xFF4D6BFE),
    ),
  };

  /// Keep persisted/remote aliases on the same visual identity. An empty id
  /// intentionally remains unknown here; callers that have domain
  /// knowledge (for example, legacy drawer conversations) must resolve that
  /// explicitly.
  static String normalizeAgentId(String agentId) {
    final normalized = agentId.trim().toLowerCase();
    return switch (normalized) {
      'clawbot' || 'clawbot-acp' => 'clawbot-acp',
      'codex' || 'codex-acp' || 'codex-remote' => 'codex-acp',
      'kimi' || 'kimi-code' || 'kimi-code-acp' => 'kimi-code-acp',
      'claude' || 'claude-code' || 'claude-code-acp' => 'claude-code-acp',
      'opencode' || 'open-code' || 'opencode-acp' => 'opencode-acp',
      'na' || 'na-cloud' => 'na-cloud',
      'pi' || 'pi-acp' || 'clawbot-pi-acp' => 'pi-acp',
      'antigravity' || 'antigravity-acp' || 'agy' => 'antigravity-acp',
      'deepseek' ||
      'deepseek-acp' ||
      'deepseek-harness' ||
      'deepseek_harness' ||
      'deepseek-harness-acp' => 'deepseek-harness-acp',
      _ => normalized,
    };
  }

  /// Whether [agentId] has an explicit visual identity supplied by the app.
  ///
  /// Known Harness artwork is already a complete mark. Presentation layers
  /// should render it directly instead of shrinking it into another circular
  /// badge, which produces the visible "circle inside a circle" for marks
  /// such as Codex. Unknown custom Harnesses still use the generic host badge.
  static bool hasKnownBrand(String agentId) {
    return normalizeAgentId(agentId) == 'na-cloud' ||
        normalizeAgentId(agentId) == 'pi-acp' ||
        _brands.containsKey(normalizeAgentId(agentId));
  }

  @override
  Widget build(BuildContext context) {
    final palette = context.clawbotPalette;
    final normalizedAgentId = normalizeAgentId(agentId);
    final brand = _brands[normalizedAgentId];
    if (normalizedAgentId == 'na-cloud') {
      return Semantics(
        label: 'Na',
        excludeSemantics: true,
        child: ClipOval(
          child: Image.asset(
            'assets/agents/na.png',
            width: size,
            height: size,
            fit: BoxFit.cover,
          ),
        ),
      );
    }
    if (normalizedAgentId == 'pi-acp') {
      return Semantics(
        label: 'Pi',
        excludeSemantics: true,
        child: Text(
          'π',
          style: TextStyle(
            fontSize: size,
            height: 1,
            fontWeight: FontWeight.w600,
            color: tint ?? fallbackColor ?? palette.accentPrimary,
          ),
        ),
      );
    }
    if (brand?.presentation == _AgentBrandPresentation.avatar) {
      return _ClawBotAgentAvatar(
        size: size,
        backgroundColor: avatarBackgroundColor,
      );
    }
    if (brand == null) {
      return Icon(
        Icons.smart_toy_outlined,
        size: size,
        color: tint ?? fallbackColor ?? palette.accentPrimary,
      );
    }
    // Monochrome brand icon using currentColor, here by brand color or theme text color color,
    // Make it visible in a dark color theme.
    final effectiveTint = tint ?? brand.brandColor ?? palette.textPrimary;
    return SvgPicture.asset(
      brand.asset,
      width: size,
      height: size,
      colorFilter: ColorFilter.mode(effectiveTint, BlendMode.srcIn),
    );
  }
}

/// The ClawBot ACP identity is user-customizable, unlike other managed Agent
/// brands. Keep the same state source as the existing picker so every
/// presentation layer updates through the notifier without a second setting.
class _ClawBotAgentAvatar extends StatefulWidget {
  const _ClawBotAgentAvatar({required this.size, this.backgroundColor});

  final double size;
  final Color? backgroundColor;

  @override
  State<_ClawBotAgentAvatar> createState() => _ClawBotAgentAvatarState();
}

class _ClawBotAgentAvatarState extends State<_ClawBotAgentAvatar> {
  @override
  void initState() {
    super.initState();
    AgentAvatarService.ensureLoaded();
  }

  @override
  Widget build(BuildContext context) {
    return ValueListenableBuilder<AgentAvatarState>(
      valueListenable: AgentAvatarService.avatarStateNotifier,
      builder: (context, state, _) {
        return AgentAvatarCircle(
          state: state,
          size: widget.size,
          showBorder: false,
          backgroundColor: widget.backgroundColor,
        );
      },
    );
  }
}

class _AgentBrand {
  const _AgentBrand(
    this.asset, {
    this.brandColor,
    this.presentation = _AgentBrandPresentation.glyph,
  });

  final String asset;
  final _AgentBrandPresentation presentation;

  /// Fixed brand color (such as Claude's coral oranges); follow the subject text color for null.
  final Color? brandColor;
}

enum _AgentBrandPresentation { glyph, avatar }
