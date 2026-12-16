import 'dart:async';

import 'package:flutter/material.dart';
import 'package:lucide_icons_flutter/lucide_icons.dart';
import 'package:ui/services/root_access_service.dart';
import 'package:ui/utils/ui.dart';
import 'package:ui/widgets/settings_ui.dart';

class RootAccessSetting extends StatefulWidget {
  const RootAccessSetting({super.key});

  @override
  State<RootAccessSetting> createState() => _RootAccessSettingState();
}

class _RootAccessSettingState extends State<RootAccessSetting>
    with WidgetsBindingObserver {
  RootAccessSnapshot _snapshot = const RootAccessSnapshot();
  bool _loaded = false;
  bool _busy = false;
  bool _failed = false;
  int _revision = 0;
  Timer? _refreshTimer;


  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _refresh();
  }

  @override
  void dispose() {
    _refreshTimer?.cancel();
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed && !_busy) _refresh();
  }

  Future<void> _refresh() async {
    if (_busy) return;
    _refreshTimer?.cancel();
    final revision = _revision;
    try {
      final snapshot = await RootAccessService.status();
      if (!mounted || revision != _revision) return;
      setState(() {
        _snapshot = snapshot;
        _loaded = true;
        _failed = false;
      });
      if (snapshot.checking) {
        _refreshTimer = Timer(const Duration(milliseconds: 500), _refresh);
      }
    } catch (_) {
      if (mounted && revision == _revision) setState(() => _failed = true);
    }
  }

  Future<void> _toggle(bool enabled) async {
    if (enabled) {
      if (_busy) return;
      final confirmed = await AppDialog.confirm(
        context,
        title: 'Enable Root access',
        content: 'Allow the agent to use Root shell and system controls. Privileged commands and changes still require your confirmation. You can disable access at any time.',
        cancelText: 'Cancel',
        confirmText: 'Enable and authorize',
      );
      if (confirmed != true || !mounted) return;
    }
    await _perform(
      () => RootAccessService.setEnabled(enabled),
      pending: RootAccessSnapshot(
        enabled: enabled,
        status: enabled ? 'CHECKING' : 'DISABLED',
      ),
    );
  }

  Future<void> _perform(
    Future<RootAccessSnapshot> Function() operation, {
    required RootAccessSnapshot pending,
  }) async {
    final revision = ++_revision;
    setState(() {
      _snapshot = pending;
      _busy = true;
      _failed = false;
    });
    try {
      final result = await operation();
      if (mounted && revision == _revision) {
        setState(() {
          _snapshot = result;
          _loaded = true;
        });
      }
    } catch (_) {
      if (mounted && revision == _revision) {
        setState(() => _busy = false);
        await _refresh();
        if (mounted && revision == _revision) setState(() => _failed = true);
      }
    } finally {
      if (mounted && revision == _revision) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        ClawBotSettingsTile(
          icon: LucideIcons.shield,
          title: 'Root access',
          subtitle: _failed
              ? 'Could not read access status. Retry below.'
              : '${_snapshot.label()}\nOptional system controls and Root shell. Requests access only after you enable it.',
          translateText: false,
          trailing: ClawBotSettingsSwitch(
            key: const ValueKey('root-access-switch'),
            value: _snapshot.enabled,
            enabled: _snapshot.enabled || (_loaded && !_busy && !_failed),
            onToggle: _toggle,
          ),
        ),
        if (_failed ||
            (_snapshot.enabled && !_snapshot.granted && !_snapshot.checking))
          ClawBotSettingsTile(
            key: const ValueKey('root-access-retry'),
            icon: LucideIcons.refreshCw,
            title: _failed
                ? 'Refresh access status'
                : 'Retry Root authorization',
            translateText: false,
            onTap: _busy
                ? null
                : () {
                    if (_failed) {
                      _refresh();
                    } else {
                      _perform(
                        RootAccessService.requestAccess,
                        pending: const RootAccessSnapshot(
                          enabled: true,
                          status: 'CHECKING',
                        ),
                      );
                    }
                  },
          ),
      ],
    );
  }
}
