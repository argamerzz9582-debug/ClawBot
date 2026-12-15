import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:lucide_icons_flutter/lucide_icons.dart';
import 'package:ui/services/web_tools_config_service.dart';
import 'package:ui/theme/theme_context.dart';
import 'package:ui/utils/ui.dart';
import 'package:ui/widgets/common_app_bar.dart';
import 'package:ui/widgets/flclash/page_activity.dart';
import 'package:ui/widgets/clawbot_adaptive_layout.dart';
import 'package:ui/widgets/settings_section_title.dart';
import 'package:ui/widgets/settings_ui.dart';

class WebToolsSettingPage extends StatefulWidget {
  const WebToolsSettingPage({super.key});

  @override
  State<WebToolsSettingPage> createState() => _WebToolsSettingPageState();
}

class _WebToolsSettingPageState extends State<WebToolsSettingPage>
    with FlClashPageLoadMixin {
  bool _loading = true;
  bool _saving = false;
  bool _hasProviderDeepSeekKey = false;
  String _providerDeepSeekBaseUrl = '';

  WebToolBackend _searchBackend = WebToolBackend.builtin;
  WebToolBackend _fetchBackend = WebToolBackend.builtin;
  WebHttpMethod _customSearchMethod = WebHttpMethod.post;
  WebHttpMethod _customFetchMethod = WebHttpMethod.post;

  bool _obscureDeepSeekKey = true;
  bool _obscureCustomSearchKey = true;
  bool _obscureCustomFetchKey = true;
  bool _showCustomSearchAdvanced = false;
  bool _showCustomFetchAdvanced = false;

  final _deepSeekBaseUrlController = TextEditingController(
    text: WebToolsConfig.defaultDeepSeekBaseUrl,
  );
  final _deepSeekApiKeyController = TextEditingController();

  final _customSearchUrlController = TextEditingController();
  final _customSearchApiKeyController = TextEditingController();
  final _customSearchBodyController = TextEditingController(
    text: CustomWebSearchConfig.defaultBodyTemplate,
  );
  final _customSearchResultsPathController = TextEditingController(
    text: CustomWebSearchConfig.defaultResultsPath,
  );
  final _customSearchTitleFieldController = TextEditingController(
    text: CustomWebSearchConfig.defaultTitleField,
  );
  final _customSearchUrlFieldController = TextEditingController(
    text: CustomWebSearchConfig.defaultUrlField,
  );
  final _customSearchSnippetFieldController = TextEditingController(
    text: CustomWebSearchConfig.defaultSnippetField,
  );
  final _customSearchHeadersController = TextEditingController();

  final _customFetchUrlController = TextEditingController();
  final _customFetchApiKeyController = TextEditingController();
  final _customFetchBodyController = TextEditingController(
    text: CustomWebFetchConfig.defaultBodyTemplate,
  );
  final _customFetchContentFieldController = TextEditingController(
    text: CustomWebFetchConfig.defaultContentField,
  );
  final _customFetchTitleFieldController = TextEditingController(
    text: CustomWebFetchConfig.defaultTitleField,
  );
  final _customFetchHeadersController = TextEditingController();


  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _deepSeekBaseUrlController.dispose();
    _deepSeekApiKeyController.dispose();
    _customSearchUrlController.dispose();
    _customSearchApiKeyController.dispose();
    _customSearchBodyController.dispose();
    _customSearchResultsPathController.dispose();
    _customSearchTitleFieldController.dispose();
    _customSearchUrlFieldController.dispose();
    _customSearchSnippetFieldController.dispose();
    _customSearchHeadersController.dispose();
    _customFetchUrlController.dispose();
    _customFetchApiKeyController.dispose();
    _customFetchBodyController.dispose();
    _customFetchContentFieldController.dispose();
    _customFetchTitleFieldController.dispose();
    _customFetchHeadersController.dispose();
    super.dispose();
  }

  Future<void> _load() => runPageLoad(#webToolsLoad, () async {
    if (!await waitForPageReady() || !mounted) return;
    setState(() => _loading = true);
    try {
      final config = await WebToolsConfigService.getConfig();
      if (!await waitForPageReady() ||
          !mounted ||
          !pageLoadIsCurrent(#webToolsLoad)) {
        return;
      }
      _applyConfig(config);
    } catch (_) {
      if (mounted) {
        showToast(
          'Failed to load web tools settings',
          type: ToastType.error,
        );
      }
    } finally {
      if (mounted) {
        setState(() => _loading = false);
      }
    }
  });

  void _applyConfig(WebToolsConfig config) {
    setState(() {
      _searchBackend = config.searchBackend;
      _fetchBackend = config.fetchBackend;
      _hasProviderDeepSeekKey = config.hasProviderDeepSeekKey;
      _providerDeepSeekBaseUrl = config.providerDeepSeekBaseUrl;
      _deepSeekBaseUrlController.text = config.deepSeekBaseUrl;
      _deepSeekApiKeyController.text = config.deepSeekApiKey;

      _customSearchMethod = config.customSearch.method;
      _customSearchUrlController.text = config.customSearch.url;
      _customSearchApiKeyController.text = config.customSearch.apiKey;
      _customSearchBodyController.text = config.customSearch.bodyTemplate;
      _customSearchResultsPathController.text = config.customSearch.resultsPath;
      _customSearchTitleFieldController.text = config.customSearch.titleField;
      _customSearchUrlFieldController.text = config.customSearch.urlField;
      _customSearchSnippetFieldController.text =
          config.customSearch.snippetField;
      _customSearchHeadersController.text = config.customSearch.headersText;

      _customFetchMethod = config.customFetch.method;
      _customFetchUrlController.text = config.customFetch.url;
      _customFetchApiKeyController.text = config.customFetch.apiKey;
      _customFetchBodyController.text = config.customFetch.bodyTemplate;
      _customFetchContentFieldController.text = config.customFetch.contentField;
      _customFetchTitleFieldController.text = config.customFetch.titleField;
      _customFetchHeadersController.text = config.customFetch.headersText;
    });
  }

  Future<void> _save() async {
    if (_saving) return;
    setState(() => _saving = true);
    try {
      final next = WebToolsConfig(
        searchBackend: _searchBackend,
        fetchBackend: _fetchBackend,
        deepSeekBaseUrl: _deepSeekBaseUrlController.text.trim(),
        deepSeekApiKey: _deepSeekApiKeyController.text.trim(),
        customSearch: CustomWebSearchConfig(
          method: _customSearchMethod,
          url: _customSearchUrlController.text.trim(),
          headersText: _customSearchHeadersController.text.trim(),
          bodyTemplate: _customSearchBodyController.text.trim(),
          resultsPath: _customSearchResultsPathController.text.trim(),
          titleField: _customSearchTitleFieldController.text.trim(),
          urlField: _customSearchUrlFieldController.text.trim(),
          snippetField: _customSearchSnippetFieldController.text.trim(),
          apiKey: _customSearchApiKeyController.text.trim(),
        ),
        customFetch: CustomWebFetchConfig(
          method: _customFetchMethod,
          url: _customFetchUrlController.text.trim(),
          headersText: _customFetchHeadersController.text.trim(),
          bodyTemplate: _customFetchBodyController.text.trim(),
          contentField: _customFetchContentFieldController.text.trim(),
          titleField: _customFetchTitleFieldController.text.trim(),
          apiKey: _customFetchApiKeyController.text.trim(),
        ),
      );
      final saved = await WebToolsConfigService.saveConfig(next);
      if (!mounted) return;
      _applyConfig(saved);
      showToast('Saved', type: ToastType.success);
    } on PlatformException catch (e) {
      if (!mounted) return;
      final message = e.message?.trim();
      showToast(
        (message != null && message.isNotEmpty)
            ? message
            : 'Failed to save',
        type: ToastType.error,
      );
    } catch (_) {
      if (!mounted) return;
      showToast('Failed to save', type: ToastType.error);
    } finally {
      if (mounted) {
        setState(() => _saving = false);
      }
    }
  }

  String _searchBackendLabel(WebToolBackend backend) => switch (backend) {
    WebToolBackend.builtin => 'Built-in (DuckDuckGo)',
    WebToolBackend.deepseek => 'DeepSeek',
    WebToolBackend.custom => 'Custom API',
  };

  String _fetchBackendLabel(WebToolBackend backend) => switch (backend) {
    WebToolBackend.builtin => 'Built-in (Static)',
    WebToolBackend.deepseek => 'DeepSeek',
    WebToolBackend.custom => 'Custom API',
  };

  List<ClawBotSettingsOption<WebToolBackend>> _backendOptions({
    required bool isSearch,
  }) => [
    for (final b in WebToolBackend.values)
      ClawBotSettingsOption(
        value: b,
        label: isSearch ? _searchBackendLabel(b) : _fetchBackendLabel(b),
      ),
  ];

  @override
  Widget build(BuildContext context) {
    final palette = context.clawbotPalette;
    final usesDeepSeek =
        _searchBackend == WebToolBackend.deepseek ||
        _fetchBackend == WebToolBackend.deepseek;
    final usesRemote =
        _searchBackend != WebToolBackend.builtin ||
        _fetchBackend != WebToolBackend.builtin;

    return Scaffold(
      backgroundColor: palette.pageBackground,
      appBar: CommonAppBar(
        title: 'Web Search & Fetch',
        primary: true,
      ),
      body: ClawBotContentWidth(
        child: SafeArea(
          top: false,
          bottom: false,
          child: _loading
              ? const Center(child: CircularProgressIndicator())
              : ListView(
                  keyboardDismissBehavior:
                      ScrollViewKeyboardDismissBehavior.onDrag,
                  padding: edgeToEdgeScrollPadding(
                    context,
                    const EdgeInsets.fromLTRB(22, 12, 22, 32),
                  ),
                  children: [
                    ClawBotSettingsGroup(
                      title: 'Services',
                      translateTitle: false,
                      dividerIndent: 18,
                      footer: Text(
                        usesRemote
                            ? 'Remote fetch automatically falls back to local static fetching on failure. Pagination reuses the in-run snapshot.'
                            : 'Built-in mode works out of the box. Switch to DeepSeek or a custom endpoint for better search quality and Markdown extraction.',
                      ),
                      children: [
                        ClawBotSettingsTile(
                          icon: LucideIcons.search,
                          title: 'Web search (web_search)',
                          translateText: false,
                          trailing: ClawBotSettingsDropdown<WebToolBackend>(
                            dropdownKey: const Key('web-tools-search-backend'),
                            value: _searchBackend,
                            selectedLabel: _searchBackendLabel(_searchBackend),
                            options: _backendOptions(isSearch: true),
                            maxWidth: 180,
                            onChanged: (value) {
                              if (value != null) {
                                setState(() => _searchBackend = value);
                              }
                            },
                          ),
                        ),
                        ClawBotSettingsTile(
                          icon: LucideIcons.fileText,
                          title: 'Web fetch (web_fetch)',
                          translateText: false,
                          trailing: ClawBotSettingsDropdown<WebToolBackend>(
                            dropdownKey: const Key('web-tools-fetch-backend'),
                            value: _fetchBackend,
                            selectedLabel: _fetchBackendLabel(_fetchBackend),
                            options: _backendOptions(isSearch: false),
                            maxWidth: 180,
                            onChanged: (value) {
                              if (value != null) {
                                setState(() => _fetchBackend = value);
                              }
                            },
                          ),
                        ),
                      ],
                    ),
                    if (usesDeepSeek) ...[
                      const SizedBox(height: 22),
                      _buildDeepSeekSection(context),
                    ],
                    if (_searchBackend == WebToolBackend.custom) ...[
                      const SizedBox(height: 22),
                      _buildCustomSearchSection(context),
                    ],
                    if (_fetchBackend == WebToolBackend.custom) ...[
                      const SizedBox(height: 22),
                      _buildCustomFetchSection(context),
                    ],
                    const SizedBox(height: 24),
                    SizedBox(
                      width: double.infinity,
                      child: FilledButton(
                        key: const Key('web-tools-save-button'),
                        onPressed: _saving ? null : _save,
                        style: FilledButton.styleFrom(
                          backgroundColor: palette.accentPrimary,
                          foregroundColor: Colors.white,
                          minimumSize: const Size.fromHeight(46),
                          shape: RoundedRectangleBorder(
                            borderRadius: BorderRadius.circular(14),
                          ),
                        ),
                        child: _saving
                            ? const SizedBox(
                                width: 18,
                                height: 18,
                                child: CircularProgressIndicator(
                                  strokeWidth: 2,
                                  color: Colors.white,
                                ),
                              )
                            : Text('Save'),
                      ),
                    ),
                  ],
                ),
        ),
      ),
    );
  }

  Widget _buildDeepSeekSection(BuildContext context) {
    final palette = context.clawbotPalette;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        SettingsSectionTitle(
          label: 'DeepSeek',
          subtitle: _hasProviderDeepSeekKey
              ? 'Automatically linked to the DeepSeek API Key in Model Providers; you can still override it here.'
              : 'Calls DeepSeek /v1/tools/search and /v1/tools/fetch. Leave API Key blank to reuse your DeepSeek provider key.',
        ),
        ClawBotSettingsCard(
          padding: const EdgeInsets.all(16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              if (_hasProviderDeepSeekKey) ...[
                Padding(
                  padding: const EdgeInsets.only(bottom: 12),
                  child: ClawBotSettingsStatusBadge(
                    label: _providerDeepSeekBaseUrl.isNotEmpty
                        ? 'Linked to DeepSeek provider ($_providerDeepSeekBaseUrl)'
                        : 'Linked to DeepSeek model provider',
                    color: const Color(0xFF2F8F4E),
                  ),
                ),
              ],
              TextField(
                key: const Key('web-tools-deepseek-base-url'),
                controller: _deepSeekBaseUrlController,
                keyboardType: TextInputType.url,
                style: context.clawbotInputTextStyle,
                decoration: clawbotSettingsInputDecoration(
                  context,
                  labelText: 'Base URL',
                  hintText: WebToolsConfig.defaultDeepSeekBaseUrl,
                ),
              ),
              const SizedBox(height: 12),
              TextField(
                key: const Key('web-tools-deepseek-api-key'),
                controller: _deepSeekApiKeyController,
                obscureText: _obscureDeepSeekKey,
                style: context.clawbotInputTextStyle,
                decoration: clawbotSettingsInputDecoration(
                  context,
                  labelText: 'API Key (optional)',
                  hintText: _hasProviderDeepSeekKey
                      ? 'Leave blank to reuse provider key'
                      : 'sk-xxxx',
                  suffixIcon: IconButton(
                    splashRadius: 18,
                    onPressed: () => setState(
                      () => _obscureDeepSeekKey = !_obscureDeepSeekKey,
                    ),
                    icon: Icon(
                      _obscureDeepSeekKey
                          ? LucideIcons.eyeOff
                          : LucideIcons.eye,
                      color: palette.textTertiary,
                      size: 18,
                    ),
                  ),
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }

  Widget _buildCustomSearchSection(BuildContext context) {
    final palette = context.clawbotPalette;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        SettingsSectionTitle(
          label: 'Custom Search',
          subtitle: 'Supports {{query}}, {{query_json}}, and {{count}} placeholders. Sends Bearer Auth when API Key is provided.',
        ),
        ClawBotSettingsGroup(
          dividerIndent: 18,
          children: [
            ClawBotSettingsTile(
              title: 'HTTP Method',
              translateText: false,
              trailing: ClawBotSettingsDropdown<WebHttpMethod>(
                value: _customSearchMethod,
                selectedLabel: _customSearchMethod.wireName,
                options: const [
                  ClawBotSettingsOption(value: WebHttpMethod.post, label: 'POST'),
                  ClawBotSettingsOption(value: WebHttpMethod.get, label: 'GET'),
                ],
                onChanged: (method) {
                  if (method != null) {
                    setState(() => _customSearchMethod = method);
                  }
                },
              ),
            ),
          ],
        ),
        const SizedBox(height: 12),
        ClawBotSettingsCard(
          padding: const EdgeInsets.all(16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              TextField(
                controller: _customSearchUrlController,
                keyboardType: TextInputType.url,
                style: context.clawbotInputTextStyle,
                decoration: clawbotSettingsInputDecoration(
                  context,
                  labelText: 'Endpoint URL',
                  hintText: 'https://api.example.com/search',
                ),
              ),
              const SizedBox(height: 12),
              TextField(
                controller: _customSearchApiKeyController,
                obscureText: _obscureCustomSearchKey,
                style: context.clawbotInputTextStyle,
                decoration: clawbotSettingsInputDecoration(
                  context,
                  labelText: 'API Key (optional)',
                  suffixIcon: IconButton(
                    splashRadius: 18,
                    onPressed: () => setState(
                      () => _obscureCustomSearchKey = !_obscureCustomSearchKey,
                    ),
                    icon: Icon(
                      _obscureCustomSearchKey
                          ? LucideIcons.eyeOff
                          : LucideIcons.eye,
                      color: palette.textTertiary,
                      size: 18,
                    ),
                  ),
                ),
              ),
              const SizedBox(height: 8),
              InkWell(
                borderRadius: BorderRadius.circular(8),
                onTap: () => setState(
                  () => _showCustomSearchAdvanced = !_showCustomSearchAdvanced,
                ),
                child: Padding(
                  padding: const EdgeInsets.symmetric(vertical: 6),
                  child: Row(
                    children: [
                      Expanded(
                        child: Text(
                          'Request Template & Field Mapping',
                          style: TextStyle(
                            fontSize: 13.5,
                            fontWeight: FontWeight.w500,
                            color: palette.accentPrimary,
                          ),
                        ),
                      ),
                      Icon(
                        _showCustomSearchAdvanced
                            ? LucideIcons.chevronUp
                            : LucideIcons.chevronDown,
                        size: 16,
                        color: palette.accentPrimary,
                      ),
                    ],
                  ),
                ),
              ),
              if (_showCustomSearchAdvanced) ...[
                const SizedBox(height: 10),
                if (_customSearchMethod == WebHttpMethod.post) ...[
                  TextField(
                    controller: _customSearchBodyController,
                    maxLines: 3,
                    minLines: 2,
                    style: context.clawbotInputTextStyle,
                    decoration: clawbotSettingsInputDecoration(
                      context,
                      labelText: 'Request Body Template (JSON)',
                    ),
                  ),
                  const SizedBox(height: 12),
                ],
                TextField(
                  controller: _customSearchResultsPathController,
                  style: context.clawbotInputTextStyle,
                  decoration: clawbotSettingsInputDecoration(
                    context,
                    labelText: 'Results Array Path',
                  ),
                ),
                const SizedBox(height: 12),
                TextField(
                  controller: _customSearchTitleFieldController,
                  style: context.clawbotInputTextStyle,
                  decoration: clawbotSettingsInputDecoration(
                    context,
                    labelText: 'Title Field',
                  ),
                ),
                const SizedBox(height: 12),
                TextField(
                  controller: _customSearchUrlFieldController,
                  style: context.clawbotInputTextStyle,
                  decoration: clawbotSettingsInputDecoration(
                    context,
                    labelText: 'URL Field',
                  ),
                ),
                const SizedBox(height: 12),
                TextField(
                  controller: _customSearchSnippetFieldController,
                  style: context.clawbotInputTextStyle,
                  decoration: clawbotSettingsInputDecoration(
                    context,
                    labelText: 'Snippet Field',
                  ),
                ),
                const SizedBox(height: 12),
                TextField(
                  controller: _customSearchHeadersController,
                  maxLines: 4,
                  minLines: 2,
                  style: context.clawbotInputTextStyle,
                  decoration: clawbotSettingsInputDecoration(
                    context,
                    labelText: 'Custom Headers (optional, Header: Value per line)',
                  ),
                ),
              ],
            ],
          ),
        ),
      ],
    );
  }

  Widget _buildCustomFetchSection(BuildContext context) {
    final palette = context.clawbotPalette;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        SettingsSectionTitle(
          label: 'Custom Fetch',
          subtitle: 'Supports {{url}}, {{raw_url}}, and {{url_json}} placeholders. Falls back to static fetch on failure.',
        ),
        ClawBotSettingsGroup(
          dividerIndent: 18,
          children: [
            ClawBotSettingsTile(
              title: 'HTTP Method',
              translateText: false,
              trailing: ClawBotSettingsDropdown<WebHttpMethod>(
                value: _customFetchMethod,
                selectedLabel: _customFetchMethod.wireName,
                options: const [
                  ClawBotSettingsOption(value: WebHttpMethod.post, label: 'POST'),
                  ClawBotSettingsOption(value: WebHttpMethod.get, label: 'GET'),
                ],
                onChanged: (method) {
                  if (method != null) {
                    setState(() => _customFetchMethod = method);
                  }
                },
              ),
            ),
          ],
        ),
        const SizedBox(height: 12),
        ClawBotSettingsCard(
          padding: const EdgeInsets.all(16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              TextField(
                controller: _customFetchUrlController,
                keyboardType: TextInputType.url,
                style: context.clawbotInputTextStyle,
                decoration: clawbotSettingsInputDecoration(
                  context,
                  labelText: 'Endpoint URL',
                  hintText: 'https://api.example.com/fetch',
                ),
              ),
              const SizedBox(height: 12),
              TextField(
                controller: _customFetchApiKeyController,
                obscureText: _obscureCustomFetchKey,
                style: context.clawbotInputTextStyle,
                decoration: clawbotSettingsInputDecoration(
                  context,
                  labelText: 'API Key (optional)',
                  suffixIcon: IconButton(
                    splashRadius: 18,
                    onPressed: () => setState(
                      () => _obscureCustomFetchKey = !_obscureCustomFetchKey,
                    ),
                    icon: Icon(
                      _obscureCustomFetchKey
                          ? LucideIcons.eyeOff
                          : LucideIcons.eye,
                      color: palette.textTertiary,
                      size: 18,
                    ),
                  ),
                ),
              ),
              const SizedBox(height: 8),
              InkWell(
                borderRadius: BorderRadius.circular(8),
                onTap: () => setState(
                  () => _showCustomFetchAdvanced = !_showCustomFetchAdvanced,
                ),
                child: Padding(
                  padding: const EdgeInsets.symmetric(vertical: 6),
                  child: Row(
                    children: [
                      Expanded(
                        child: Text(
                          'Request Template & Field Mapping',
                          style: TextStyle(
                            fontSize: 13.5,
                            fontWeight: FontWeight.w500,
                            color: palette.accentPrimary,
                          ),
                        ),
                      ),
                      Icon(
                        _showCustomFetchAdvanced
                            ? LucideIcons.chevronUp
                            : LucideIcons.chevronDown,
                        size: 16,
                        color: palette.accentPrimary,
                      ),
                    ],
                  ),
                ),
              ),
              if (_showCustomFetchAdvanced) ...[
                const SizedBox(height: 10),
                if (_customFetchMethod == WebHttpMethod.post) ...[
                  TextField(
                    controller: _customFetchBodyController,
                    maxLines: 3,
                    minLines: 2,
                    style: context.clawbotInputTextStyle,
                    decoration: clawbotSettingsInputDecoration(
                      context,
                      labelText: 'Request Body Template (JSON)',
                    ),
                  ),
                  const SizedBox(height: 12),
                ],
                TextField(
                  controller: _customFetchContentFieldController,
                  style: context.clawbotInputTextStyle,
                  decoration: clawbotSettingsInputDecoration(
                    context,
                    labelText: 'Content Field Path (blank = raw response text)',
                  ),
                ),
                const SizedBox(height: 12),
                TextField(
                  controller: _customFetchTitleFieldController,
                  style: context.clawbotInputTextStyle,
                  decoration: clawbotSettingsInputDecoration(
                    context,
                    labelText: 'Title Field',
                  ),
                ),
                const SizedBox(height: 12),
                TextField(
                  controller: _customFetchHeadersController,
                  maxLines: 4,
                  minLines: 2,
                  style: context.clawbotInputTextStyle,
                  decoration: clawbotSettingsInputDecoration(
                    context,
                    labelText: 'Custom Headers (optional, Header: Value per line)',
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
