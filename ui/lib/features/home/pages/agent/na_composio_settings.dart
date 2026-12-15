import 'package:flutter/material.dart';
import 'package:lucide_icons_flutter/lucide_icons.dart';
import 'package:url_launcher/url_launcher.dart';

/// An editor for server-owned connector configuration. The private key is
/// write-only and is never initialized from a server response or local storage.
class NaComposioSettings extends StatefulWidget {
  const NaComposioSettings({
    super.key,
    required this.settings,
    required this.busy,
    required this.onSave,
  });
  final Map<String, dynamic> settings;
  final bool busy;
  final Future<Map<String, dynamic>?> Function(Map<String, dynamic>) onSave;
  @override
  State<NaComposioSettings> createState() => _NaComposioSettingsState();
}

class _NaComposioSettingsState extends State<NaComposioSettings> {
  final _key = TextEditingController();
  final _retired = <TextEditingController>[];
  final _rows = <_ToolkitFields>[];
  bool _enabled = false, _clearKey = false, _dirty = false, _saving = false;
  int _revision = 0;
  String? _error;

  @override
  void initState() {
    super.initState();
    _adopt(widget.settings);
  }

  @override
  void didUpdateWidget(covariant NaComposioSettings oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.settings['revision'] != oldWidget.settings['revision'] &&
        !_dirty &&
        !_saving) {
      _adopt(widget.settings);
    }
  }

  void _adopt(Map<String, dynamic> settings) {
    for (final row in _rows) {
      _retired.addAll([row.slug, row.authConfig]);
    }
    _rows.clear();
    final configs = settings['authConfigs'] is Map
        ? settings['authConfigs'] as Map
        : const {};
    for (final slug
        in (settings['toolkits'] as List? ?? []).whereType<String>()) {
      _rows.add(_ToolkitFields(slug, configs[slug]?.toString() ?? ''));
    }
    _revision = (settings['revision'] as num?)?.toInt() ?? 0;
    _enabled = settings['enabled'] == true;
    _clearKey = false;
    _dirty = false;
    _error = null;
    _key.clear();
  }

  @override
  void dispose() {
    _key.dispose();
    for (final row in _rows) {
      row.slug.dispose();
      row.authConfig.dispose();
    }
    for (final controller in _retired) {
      controller.dispose();
    }
    super.dispose();
  }

  Future<void> _save() async {
    if (widget.busy || _saving) return;
    if (_key.text.trim().startsWith('ck_')) {
      setState(() => _error = 'ck_ is a consumer key. Use a project key starting with ak_.');
      return;
    }
    final toolkits = <String>[], authConfigs = <String, String>{};
    for (final row in _rows) {
      final slug = row.slug.text.trim(), config = row.authConfig.text.trim();
      if (!RegExp(r'^[a-z0-9_][a-z0-9_-]{0,63}$').hasMatch(slug) ||
          toolkits.contains(slug)) {
        setState(() => _error = 'The application identifier needs to be a lowercase letter, such as gmail, and cannot be repeated.');
        return;
      }
      toolkits.add(slug);
      if (config.isNotEmpty) authConfigs[slug] = config;
    }
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      final saved = await widget.onSave({
        'expectedRevision': _revision,
        'enabled': _enabled,
        'toolkits': toolkits,
        'authConfigs': authConfigs,
        if (_clearKey)
          'clearApiKey': true
        else if (_key.text.trim().isNotEmpty)
          'apiKey': _key.text.trim(),
      });
      if (mounted && saved != null) setState(() => _adopt(saved));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final disabled = widget.busy || _saving;
    final keyConfigured = widget.settings['apiKeyConfigured'] == true;
    final changedElsewhere =
        _dirty && _revision != (widget.settings['revision'] as num?)?.toInt();
    return Column(
      key: const Key('na-composio-settings'),
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text('Connection services', style: Theme.of(context).textTheme.titleMedium),
        const SizedBox(height: 6),
        Text(keyConfigured ? 'Configuring the project key; can be replaced below' : 'Unconfigured project key; Set it below'),
        const SizedBox(height: 4),
        SwitchListTile(
          contentPadding: EdgeInsets.zero,
          title: const Text('Enable the connection service'),
          value: _enabled,
          onChanged: disabled
              ? null
              : (value) => setState(() {
                  _enabled = value;
                  _dirty = true;
                }),
        ),
        TextField(
          key: const Key('na-composio-api-key'),
          controller: _key,
          obscureText: true,
          enabled: !disabled && !_clearKey,
          autocorrect: false,
          enableSuggestions: false,
          decoration: InputDecoration(
            labelText: 'The project key',
            hintText: keyConfigured ? 'Leave the space to retain the existing key' : 'Start with ak_',
          ),
          onChanged: (_) => setState(() => _dirty = true),
        ),
        if (keyConfigured)
          CheckboxListTile(
            contentPadding: EdgeInsets.zero,
            title: const Text('Clear the server key'),
            value: _clearKey,
            onChanged: disabled
                ? null
                : (value) => setState(() {
                    _clearKey = value == true;
                    _dirty = true;
                    if (_clearKey) _key.clear();
                  }),
          ),
        if (_error != null)
          Text(
            _error!,
            style: TextStyle(color: Theme.of(context).colorScheme.error),
          ),
        if (changedElsewhere) const Text('The settings have been updated on other devices, please reload.'),
        Wrap(
          spacing: 12,
          children: [
            FilledButton(
              key: const Key('na-composio-settings-save'),
              onPressed: disabled ? null : _save,
              child: Text(_saving ? 'Saving…' : 'Save'),
            ),
            TextButton.icon(
              key: const Key('na-composio-get-key'),
              onPressed: disabled
                  ? null
                  : () async {
                      var opened = false;
                      try {
                        opened = await launchUrl(
                          Uri.parse(
                            'https://dashboard.composio.dev/~/project/settings/api-keys',
                          ),
                          mode: LaunchMode.externalApplication,
                        );
                      } catch (_) {
                        // Keep plugin failures local and never include form values.
                      }
                      if (!opened && mounted) {
                        setState(() => _error = 'Unable to open the key page, please check the network and try again.');
                      }
                    },
              icon: const Icon(LucideIcons.externalLink, size: 16),
              label: const Text('Get the key'),
            ),
            if (changedElsewhere)
              TextButton(
                onPressed: disabled
                    ? null
                    : () => setState(() => _adopt(widget.settings)),
                child: const Text('Reloaded'),
              ),
          ],
        ),
        const Padding(
          padding: EdgeInsets.symmetric(vertical: 12),
          child: Text('The key is only saved on the server side.'),
        ),
        ExpansionTile(
          key: const Key('na-composio-advanced-settings'),
          tilePadding: EdgeInsets.zero,
          title: const Text('Application and Authorization Configuration'),
          subtitle: Text('${_rows.length} Applications.. Optional advanced settings'),
          children: [
            for (var index = 0; index < _rows.length; index++)
              Padding(
                key: ObjectKey(_rows[index]),
                padding: const EdgeInsets.only(bottom: 16),
                child: Column(
                  children: [
                    Row(
                      children: [
                        Expanded(
                          child: TextField(
                            controller: _rows[index].slug,
                            enabled: !disabled,
                            decoration: const InputDecoration(
                              labelText: 'Application of the logo',
                              hintText: 'For example, Gmail and Slack.',
                            ),
                            onChanged: (_) => _dirty = true,
                          ),
                        ),
                        IconButton(
                          tooltip: 'Remove this application',
                          onPressed: disabled
                              ? null
                              : () => setState(() {
                                  final row = _rows.removeAt(index);
                                  _retired.addAll([row.slug, row.authConfig]);
                                  _dirty = true;
                                }),
                          icon: const Icon(LucideIcons.minus, size: 18),
                        ),
                      ],
                    ),
                    const SizedBox(height: 10),
                    TextField(
                      controller: _rows[index].authConfig,
                      enabled: !disabled,
                      decoration: const InputDecoration(
                        labelText: 'Authorization configuration ID (optional)',
                        hintText: 'Leave the space to use default hosting authorization',
                      ),
                      onChanged: (_) => _dirty = true,
                    ),
                  ],
                ),
              ),
            Align(
              alignment: Alignment.centerLeft,
              child: TextButton.icon(
                onPressed: disabled || _rows.length >= 30
                    ? null
                    : () => setState(() {
                        _rows.add(_ToolkitFields('', ''));
                        _dirty = true;
                      }),
                icon: const Icon(LucideIcons.plus, size: 16),
                label: const Text('Add an application'),
              ),
            ),
          ],
        ),
        const SizedBox(height: 16),
      ],
    );
  }
}

class _ToolkitFields {
  _ToolkitFields(String slug, String authConfig)
    : slug = TextEditingController(text: slug),
      authConfig = TextEditingController(text: authConfig);
  final TextEditingController slug;
  final TextEditingController authConfig;
}
