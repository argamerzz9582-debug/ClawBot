import 'dart:async';
import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:lucide_icons_flutter/lucide_icons.dart';
import 'package:ui/services/agent_runtime_service.dart';
import 'package:ui/theme/theme_context.dart';
import 'package:ui/widgets/common_app_bar.dart';
import 'package:ui/widgets/clawbot_adaptive_layout.dart';
import 'package:ui/widgets/clawbot_circle_button.dart';

typedef NaComposioEventsRequest = Future<Map<String, dynamic>> Function(
  String operation, {
  String? id,
  Map<String, dynamic> payload,
});

/// Server resource management only. The supplied callback owns the Na identity.
class NaComposioEventsPage extends StatefulWidget {
  const NaComposioEventsPage({super.key, required this.request, this.ownerKey});
  final NaComposioEventsRequest request;
  final Object? ownerKey;

  @override
  State<NaComposioEventsPage> createState() => _NaComposioEventsPageState();
}

class _NaComposioEventsPageState extends State<NaComposioEventsPage> {
  final _url = TextEditingController(), _secret = TextEditingController();
  final _config = TextEditingController(text: '{}');
  Map<String, dynamic> _settings = {}, _definition = {};
  List<Map<String, dynamic>> _triggers = [],
      _accounts = [],
      _routines = [],
      _types = [];
  List<String> _toolkits = [];
  String? _toolkit, _account, _routine, _cursor, _error, _resourceWarning;
  bool _enabled = false,
      _clearSecret = false,
      _loading = true,
      _busy = false,
      _ready = false,
      _catalogLoading = false,
      _confirming = false;
  int _generation = 0,
      _catalogGeneration = 0,
      _definitionGeneration = 0,
      _mutationGeneration = 0;

  Map<String, dynamic> _map(dynamic value) =>
      value is Map ? value.map((k, v) => MapEntry(k.toString(), v)) : {};
  List<Map<String, dynamic>> _list(dynamic value) =>
      value is List ? value.whereType<Map>().map(_map).toList() : [];
  String _json(dynamic value) =>
      const JsonEncoder.withIndent('  ').convert(value);
  bool get _disabled => !_ready || _loading || _busy;

  @override
  void initState() {
    super.initState();
    unawaited(_load());
  }

  @override
  void didUpdateWidget(covariant NaComposioEventsPage oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.ownerKey != widget.ownerKey ||
        oldWidget.request != widget.request) {
      ++_generation;
      ++_catalogGeneration;
      ++_definitionGeneration;
      ++_mutationGeneration;
      _secret.clear();
      _url.clear();
      _config.text = '{}';
      _definition = {};
      _types = [];
      _accounts = [];
      _routines = [];
      _triggers = [];
      _settings = {};
      _account = null;
      _routine = null;
      _toolkit = null;
      _cursor = null;
      _busy = false;
      unawaited(_load());
    }
  }

  @override
  void dispose() {
    ++_generation;
    ++_catalogGeneration;
    ++_definitionGeneration;
    ++_mutationGeneration;
    _url.dispose();
    _secret.dispose();
    _config.dispose();
    super.dispose();
  }

  String _message(Object error) {
    if (error is StateError) return error.message.toString();
    if (error is PlatformException &&
        error.code == 'AGENT_RUNTIME_CALL_FAILED' &&
        error.message?.trim().isNotEmpty == true) {
      return error.message!.trim();
    }
    return formatAgentRuntimeErrorForUser(error, fallback: 'The action could not be completed. Refresh the status and try again.');
  }

  void _adopt(Map<String, dynamic> settings) {
    _settings = settings;
    _enabled = settings['enabled'] == true;
    _url.text = settings['publicUrl']?.toString() ?? '';
    _secret.clear();
    _clearSecret = false;
  }

  Future<void> _load() async {
    final generation = ++_generation, request = widget.request;
    setState(() {
      _loading = true;
      _ready = false;
      _error = null;
    });
    try {
      final response = await request('composio.events.list');
      List<Map<String, dynamic>> accounts = [], routines = [];
      List<String> toolkits = [];
      String? warning;
      try {
        final data = await Future.wait([
          request('composio.read'),
          request('routines.list'),
        ]);
        accounts = _list(data[0]['accounts'])
            .where((a) => a['status'] == 'ACTIVE')
            .toList();
        toolkits = (data[0]['toolkits'] as List? ?? [])
            .whereType<String>()
            .toList();
        routines = _list(data[1]['routines'])
            .where((r) => r['trigger'] == 'event' && r['enabled'] == true)
            .toList();
      } catch (_) {
        await request('status');
        warning = 'Accounts and routines are temporarily unavailable; event settings can still be edited.';
      }
      if (!mounted || generation != _generation || request != widget.request) {
        return;
      }
      setState(() {
        _adopt(_map(response['settings']));
        _triggers = _list(response['triggers']);
        _accounts = accounts;
        _routines = routines;
        if (!accounts.any(
          (a) => a['id'] == _account && a['toolkit'] == _definition['toolkit'],
        )) {
          _account = null;
        }
        if (!routines.any((r) => r['id'] == _routine)) _routine = null;
        _toolkits = toolkits;
        _resourceWarning = warning;
        _ready = true;
      });
    } catch (error) {
      if (mounted && generation == _generation) {
        setState(() => _error = _message(error));
      }
    } finally {
      if (mounted && generation == _generation) {
        setState(() => _loading = false);
      }
    }
  }

  Future<Map<String, dynamic>?> _mutate(
    String operation, {
    String? id,
    Map<String, dynamic> payload = const {},
  }) async {
    if (_disabled) return null;
    final generation = _generation, request = widget.request;
    final mutation = ++_mutationGeneration;
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      await request('status');
      if (!mounted || generation != _generation || request != widget.request) {
        return null;
      }
      final result = await request(operation, id: id, payload: payload);
      if (!mounted || generation != _generation || request != widget.request) {
        return null;
      }
      _secret.clear();
      await _load();
      return result;
    } catch (error) {
      if (mounted && generation == _generation) {
        setState(() {
          _error = _message(error);
          if (error is StateError) _ready = false;
        });
      }
      return null;
    } finally {
      if (mounted &&
          request == widget.request &&
          mutation == _mutationGeneration) {
        setState(() => _busy = false);
      }
    }
  }

  bool _validUrl() {
    final value = Uri.tryParse(_url.text.trim());
    if (value == null ||
        value.scheme != 'https' ||
        value.host.isEmpty ||
        value.userInfo.isNotEmpty ||
        value.hasQuery ||
        value.hasFragment) {
      setState(() => _error = 'Enter a public HTTPS URL without credentials, tokens, or query parameters.');
      return false;
    }
    return true;
  }

  Future<void> _save() async {
    if (_url.text.trim().isNotEmpty && !_validUrl()) return;
    await _mutate(
      'composio.events.settings.update',
      payload: {
        'expectedRevision': _settings['revision'],
        'enabled': _enabled,
        'publicUrl': _url.text.trim(),
        if (_clearSecret)
          'clearSigningSecret': true
        else if (_secret.text.isNotEmpty)
          'signingSecret': _secret.text,
      },
    );
  }

  Future<void> _catalog({bool append = false}) async {
    if (_disabled || _catalogLoading || (append && _cursor == null)) return;
    final generation = ++_catalogGeneration,
        request = widget.request,
        owner = widget.ownerKey;
    setState(() {
      _catalogLoading = true;
      _error = null;
    });
    try {
      final result = await request(
        'composio.events.catalog',
        payload: {
          'limit': 30,
          if (_toolkit != null) 'toolkit': _toolkit,
          if (append) 'cursor': _cursor,
        },
      );
      if (!mounted ||
          generation != _catalogGeneration ||
          request != widget.request ||
          owner != widget.ownerKey) {
        return;
      }
      setState(() {
        _types = <String, Map<String, dynamic>>{
          if (append)
            for (final item in _types) item['slug'].toString(): item,
          for (final item in _list(result['items']))
            item['slug'].toString(): item,
        }.values.toList();
        _cursor = result['nextCursor'] as String?;
      });
    } catch (error) {
      if (mounted && generation == _catalogGeneration) {
        setState(() => _error = _message(error));
      }
    } finally {
      if (mounted && generation == _catalogGeneration) {
        setState(() => _catalogLoading = false);
      }
    }
  }

  Future<void> _select(Map<String, dynamic> type) async {
    if (_disabled) return;
    final generation = ++_definitionGeneration, request = widget.request;
    setState(() {
      _definition = {};
      _error = null;
      _account = null;
      _routine = null;
      _config.text = '{}';
    });
    try {
      final definition = await request(
        'composio.events.describe',
        payload: {'slug': type['slug']},
      );
      if (!mounted ||
          generation != _definitionGeneration ||
          request != widget.request) {
        return;
      }
      setState(() => _definition = definition);
    } catch (error) {
      if (mounted && generation == _definitionGeneration) {
        setState(() => _error = _message(error));
      }
    }
  }

  Map<String, dynamic>? _parseConfig(String value) {
    try {
      final decoded = jsonDecode(value);
      if (decoded is! Map<String, dynamic>) throw const FormatException();
      if (value.contains('[redacted]')) throw const FormatException();
      return decoded;
    } catch (_) {
      setState(() => _error = 'Please fill in the JSON object; the hidden private configuration value needs to be re-entered.');
      return null;
    }
  }

  Future<bool> _confirm(String title, String message) async {
    if (_disabled || _confirming) return false;
    final generation = _generation, request = widget.request;
    _confirming = true;
    try {
      final accepted = await showDialog<bool>(
        context: context,
        builder: (context) => AlertDialog(
          title: Text(title),
          scrollable: true,
          content: Text(message),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context, false),
              child: const Text('Cancel'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(context, true),
              child: const Text('Confirm'),
            ),
          ],
        ),
      );
      return accepted == true &&
          mounted &&
          generation == _generation &&
          request == widget.request;
    } finally {
      _confirming = false;
    }
  }

  Future<void> _create() async {
    if (_definition.isEmpty ||
        _account == null ||
        _routine == null ||
        _disabled) {
      return;
    }
    final config = _parseConfig(_config.text);
    if (config == null) return;
    if (!await _confirm(
      'Create app event subscription',
      '${_definition['name'] ?? _definition['slug']}\nAccount: $_account\nRoutine: ${_routines.where((r) => r['id'] == _routine).first['title']}\n\nThis registers a listener in Composio. Matching events are forwarded to the selected routine; app actions still follow authorization and review policies.',
    )) {
      return;
    }
    await _mutate(
      'composio.events.create',
      payload: {
        'slug': _definition['slug'],
        'routineId': _routine,
        'accountId': _account,
        'config': config,
      },
    );
  }

  Future<void> _edit(Map<String, dynamic> row) async {
    if (_disabled || _confirming) return;
    final generation = _generation,
        request = widget.request,
        controller = TextEditingController(text: _json(row['config'] ?? {}));
    _confirming = true;
    try {
      final value = await showDialog<String>(
        context: context,
        builder: (context) => AlertDialog(
          title: const Text('Edit event configuration'),
          scrollable: true,
          content: TextField(
            key: const Key('na-event-edit-config'),
            controller: controller,
            minLines: 4,
            maxLines: 12,
            decoration: const InputDecoration(labelText: 'Configuration JSON'),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context),
              child: const Text('Cancel'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(context, controller.text),
              child: const Text('Save'),
            ),
          ],
        ),
      );
      if (value == null ||
          !mounted ||
          generation != _generation ||
          request != widget.request) {
        return;
      }
      final config = _parseConfig(value);
      if (config != null) {
        await _mutate(
          'composio.events.update',
          id: row['id'].toString(),
          payload: {'config': config},
        );
      }
    } finally {
      _confirming = false;
      controller.dispose();
    }
  }

  @override
  Widget build(BuildContext context) {
    final eligible = _accounts
        .where((a) => a['toolkit'] == _definition['toolkit'])
        .toList();
    return Scaffold(
      backgroundColor: context.clawbotPalette.pageBackground,
      appBar: CommonAppBar(
        primary: true,
        title: 'App events',
        onBackPressed: () => Navigator.of(context).pop(),
        actions: [
          Padding(
            padding: const EdgeInsets.only(right: 12),
            child: ClawBotCircleButton(
              icon: LucideIcons.refreshCw,
              tooltip: 'Refresh application events',
              onPressed: _busy ? null : _load,
            ),
          ),
        ],
      ),
      body: SafeArea(
        top: false,
        child: ClawBotContentWidth(
          child: SingleChildScrollView(
            key: const Key('na-composio-events-scroll'),
            padding: const EdgeInsets.fromLTRB(18, 12, 18, 28),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Text('Connected apps can wake Na when something changes, and results can arrive as Android notifications. Scheduled proactive messages do not require a public callback URL.'),
                const SizedBox(height: 20),
                if (_loading || _busy)
                  const LinearProgressIndicator(minHeight: 2),
                if (_error != null)
                  Padding(
                    padding: const EdgeInsets.symmetric(vertical: 10),
                    child: Text(
                      _error!,
                      key: const Key('na-events-error'),
                      style: TextStyle(
                        color: Theme.of(context).colorScheme.error,
                      ),
                    ),
                  ),
                if (_resourceWarning != null) Text(_resourceWarning!),
                Text(
                  _settings['enabled'] == true ? 'Event Receiving is open' : 'Event reception is not open',
                  style: Theme.of(context).textTheme.titleMedium,
                ),
                Text(
                  _settings['providerRegistered'] == true
                      ? 'Composio Registered to call back'
                      : 'No confirmation of Composio callback registration',
                ),
                Text(
                  _settings['deliveryVerifiedAt'] != null
                      ? 'Events that have received verification by signature'
                      : 'Events that have not received verification by signature',
                ),
                const SizedBox(height: 16),
                TextField(
                  key: const Key('na-event-public-url'),
                  controller: _url,
                  enabled: !_disabled,
                  decoration: const InputDecoration(
                    labelText: 'Public Network HTTPS callback URL',
                    hintText: 'https://your-na.example/api/integrations/composio/events/receive',
                  ),
                ),
                const Padding(
                  padding: EdgeInsets.only(top: 8, bottom: 12),
                  child: Text('An external accessible Na address is required. Fill in only the local address or save settings, does not mean that Composio has been able to deliver.'),
                ),
                FilledButton(
                  onPressed: _disabled
                      ? null
                      : () async {
                          if (_validUrl() &&
                              await _confirm(
                                'Configure event reception',
                                'Register this address to the current Composio project: \n${_url.text.trim()}\n\n is not covered when you have another Webhook subscription. The signature key is saved only on the Na server.',
                              )) {
                            await _mutate(
                              'composio.events.webhook',
                              payload: {
                                'expectedRevision': _settings['revision'],
                                'publicUrl': _url.text.trim(),
                              },
                            );
                          }
                        },
                  child: const Text('Configure event reception'),
                ),
                const SizedBox(height: 16),
                ExpansionTile(
                  tilePadding: EdgeInsets.zero,
                  title: const Text('Already available or manually configured'),
                  children: [
                    SwitchListTile(
                      contentPadding: EdgeInsets.zero,
                      title: const Text('Enable event reception'),
                      value: _enabled,
                      onChanged: _disabled
                          ? null
                          : (value) => setState(() => _enabled = value),
                    ),
                    TextField(
                      key: const Key('na-event-signing-secret'),
                      controller: _secret,
                      obscureText: true,
                      autocorrect: false,
                      enableSuggestions: false,
                      enabled: !_disabled && !_clearSecret,
                      decoration: InputDecoration(
                        labelText: 'Composio Webhook Signature Key',
                        hintText: _settings['signingSecretConfigured'] == true
                            ? 'Leave the space to retain the existing key'
                            : 'Write only to the server, not back to the display',
                      ),
                    ),
                    if (_settings['signingSecretConfigured'] == true)
                      CheckboxListTile(
                        contentPadding: EdgeInsets.zero,
                        title: const Text('Clear the server signature key'),
                        value: _clearSecret,
                        onChanged: _disabled
                            ? null
                            : (value) => setState(() {
                                _clearSecret = value == true;
                                if (_clearSecret) _secret.clear();
                              }),
                      ),
                    Wrap(
                      spacing: 8,
                      children: [
                        FilledButton(
                          onPressed: _disabled ? null : _save,
                          child: const Text('Save event settings'),
                        ),
                        if (_settings['subscriptionId'] != null)
                          TextButton(
                            onPressed: _disabled
                                ? null
                                : () async {
                                    if (await _confirm(
                                      'Remove a callback subscription from Na',
                                      'Remove only native registrations and check for consistent Na callbacks. Other subscriptions will not be changed.',
                                    )) {
                                      await _mutate(
                                        'composio.events.webhookRemove',
                                        payload: {
                                          'expectedRevision':
                                              _settings['revision'],
                                        },
                                      );
                                    }
                                  },
                            child: const Text('Remove the Na callback'),
                          ),
                      ],
                    ),
                  ],
                ),
                const Divider(height: 32),
                LayoutBuilder(
                  builder: (context, constraints) {
                    final title = Text(
                      'Event Subscriptions',
                      style: Theme.of(context).textTheme.titleMedium,
                    );
                    final syncButton = TextButton(
                      onPressed: _disabled
                          ? null
                          : () => _mutate('composio.events.reconcile'),
                      child: const Text('Synchronized upstream state'),
                    );
                    // The sync label alone is wider than a phone's content
                    // column; stacking keeps the title readable and lets the
                    // button label wrap instead of overflowing the row.
                    if (constraints.maxWidth < 560) {
                      return Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [title, syncButton],
                      );
                    }
                    return Row(
                      children: [Expanded(child: title), syncButton],
                    );
                  },
                ),
                if (_triggers.isEmpty)
                  const Padding(
                    padding: EdgeInsets.symmetric(vertical: 12),
                    child: Text('No event subscription has been created.'),
                  ),
                for (final row in _triggers)
                  Padding(
                    padding: const EdgeInsets.only(bottom: 16),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        SwitchListTile(
                          contentPadding: EdgeInsets.zero,
                          title: Text(row['slug']?.toString() ?? 'App event'),
                          subtitle: Text(
                            row['stale'] == true
                                ? 'Connection settings have changed and need to be re-checked'
                                : '${row['state'] ?? 'unknown'} · ${row['accountId'] ?? ''}',
                          ),
                          value: row['enabled'] == true,
                          onChanged: _disabled
                              ? null
                              : (enabled) => _mutate(
                                  'composio.events.update',
                                  id: row['id'].toString(),
                                  payload: {'enabled': enabled},
                                ),
                        ),
                        if (row['problem'] != null)
                          Text(row['problem'].toString()),
                        Wrap(
                          spacing: 8,
                          children: [
                            TextButton(
                              onPressed: _disabled ? null : () => _edit(row),
                              child: const Text('Editorial configuration'),
                            ),
                            TextButton(
                              onPressed: _disabled
                                  ? null
                                  : () async {
                                      if (await _confirm(
                                        'Delete event subscription',
                                        'Stop monitoring events for this routine? Shared listeners remain active for other routines.',
                                      )) {
                                        await _mutate(
                                          'composio.events.delete',
                                          id: row['id'].toString(),
                                        );
                                      }
                                    },
                              child: const Text('Delete Subscriptions'),
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                const Divider(height: 32),
                Text('Creating a subscription', style: Theme.of(context).textTheme.titleMedium),
                const SizedBox(height: 8),
                DropdownButtonFormField<String>(
                  key: const Key('na-events-toolkit'),
                  initialValue: _toolkit,
                  isExpanded: true,
                  decoration: const InputDecoration(labelText: 'Screening for open applications'),
                  items: [
                    const DropdownMenuItem(value: null, child: Text('All are open applications.')),
                    for (final toolkit in _toolkits)
                      DropdownMenuItem(value: toolkit, child: Text(toolkit)),
                  ],
                  onChanged: _disabled
                      ? null
                      : (value) {
                          ++_catalogGeneration;
                          setState(() {
                            _toolkit = value;
                            _types = [];
                            _cursor = null;
                            _catalogLoading = false;
                          });
                          unawaited(_catalog());
                        },
                ),
                TextButton(
                  onPressed: _disabled || _catalogLoading
                      ? null
                      : () => _catalog(),
                  child: Text(_catalogLoading ? 'The type of event is being read...' : 'Viewing Event Types'),
                ),
                for (final type in _types)
                  ListTile(
                    contentPadding: EdgeInsets.zero,
                    title: Text(
                      type['name']?.toString() ?? type['slug'].toString(),
                    ),
                    subtitle: Text(type['slug'].toString()),
                    trailing: const Icon(LucideIcons.chevronRight, size: 18),
                    onTap: _disabled ? null : () => _select(type),
                  ),
                if (_cursor != null)
                  TextButton(
                    onPressed: _disabled || _catalogLoading
                        ? null
                        : () => _catalog(append: true),
                    child: const Text('Load more event types'),
                  ),
                if (_definition.isNotEmpty) ...[
                  Text(
                    _definition['name']?.toString() ??
                        _definition['slug'].toString(),
                    style: Theme.of(context).textTheme.titleSmall,
                  ),
                  Text(_definition['description']?.toString() ?? ''),
                  if (_definition['instructions']?.toString().isNotEmpty ==
                      true)
                    Text(_definition['instructions'].toString()),
                  ExpansionTile(
                    tilePadding: EdgeInsets.zero,
                    title: const Text('Full event configuration and data definition'),
                    children: [
                      SelectableText(
                        _json({
                          'version': _definition['version'],
                          'configSchema': _definition['configSchema'],
                          'payloadSchema': _definition['payloadSchema'],
                        }),
                      ),
                    ],
                  ),
                  DropdownButtonFormField<String>(
                    key: ValueKey('na-event-account:${_definition['slug']}'),
                    initialValue: _account,
                    isExpanded: true,
                    decoration: const InputDecoration(labelText: 'Execute an account'),
                    items: [
                      for (final account in eligible)
                        DropdownMenuItem(
                          value: account['id'].toString(),
                          child: Text(
                            account['label']?.toString() ??
                                account['id'].toString(),
                            overflow: TextOverflow.ellipsis,
                          ),
                        ),
                    ],
                    onChanged: _disabled
                        ? null
                        : (value) => setState(() => _account = value),
                  ),
                  if (eligible.isEmpty) const Text('Please connect to the application\'s account number first.'),
                  const SizedBox(height: 12),
                  DropdownButtonFormField<String>(
                    key: ValueKey('na-event-routine:${_definition['slug']}'),
                    initialValue: _routine,
                    isExpanded: true,
                    decoration: const InputDecoration(labelText: 'Routine for events'),
                    items: [
                      for (final routine in _routines)
                        DropdownMenuItem(
                          value: routine['id'].toString(),
                          child: Text(
                            routine['title'].toString(),
                            overflow: TextOverflow.ellipsis,
                          ),
                        ),
                    ],
                    onChanged: _disabled
                        ? null
                        : (value) => setState(() => _routine = value),
                  ),
                  if (_routines.isEmpty) const Text('Create and enable an event routine on the Routines tab or in chat.'),
                  const SizedBox(height: 12),
                  TextField(
                    key: const Key('na-event-config-json'),
                    controller: _config,
                    minLines: 3,
                    maxLines: 8,
                    enabled: !_disabled,
                    decoration: const InputDecoration(
                      labelText: 'Event configuration JSON',
                      hintText: '{}',
                    ),
                  ),
                  const SizedBox(height: 12),
                  FilledButton(
                    onPressed:
                        _disabled ||
                            _settings['configured'] != true ||
                            _account == null ||
                            _routine == null
                        ? null
                        : _create,
                    child: const Text('Creating an Event Subscription'),
                  ),
                  if (_settings['configured'] != true)
                    const Text('Set up event reception before creating a subscription. Scheduled proactive messages work without it.'),
                ],
              ],
            ),
          ),
        ),
      ),
    );
  }
}
