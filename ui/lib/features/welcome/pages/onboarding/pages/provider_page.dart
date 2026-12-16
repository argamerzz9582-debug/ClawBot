import 'package:flutter/material.dart';
import 'package:lucide_icons_flutter/lucide_icons.dart';
import 'package:ui/features/my/pages/account/account_page.dart';
import 'package:ui/theme/theme_context.dart';

import '../widgets/onboarding_page_scaffold.dart';

/// Sign in or register directly inside the tutorial, using the shared auth form.
class OnboardingProviderPage extends StatelessWidget {
  const OnboardingProviderPage({super.key, this.keyboardVisible = false});

  /// Keyboard state read above the enclosing [Scaffold]. A resizing Scaffold
  /// strips the bottom view inset from its body's MediaQuery, so reading
  /// `MediaQuery.viewInsetsOf` inside this page always reports zero.
  final bool keyboardVisible;

  @override
  Widget build(BuildContext context) {
    final hideIntro =
        keyboardVisible || MediaQuery.viewInsetsOf(context).bottom > 0;
    return Align(
      alignment: Alignment.topCenter,
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 760),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (!hideIntro)
              Padding(
                padding: const EdgeInsets.fromLTRB(20, 20, 20, 12),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    OnboardingPageHeading(
                      icon: LucideIcons.logIn,
                      title: 'Sign in or register',
                    ),
                    const SizedBox(height: 10),
                    Text(
                      'Sign in to use the platform AI service and quota. You can also sign in later or configure your own model.',
                      style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                        color: context.clawbotPalette.textSecondary,
                        height: 1.65,
                      ),
                    ),
                  ],
                ),
              ),
            const Expanded(
              child: AccountPage.authOnly(
                key: ValueKey('tutorial-inline-account-auth'),
                showAuthHeading: false,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
