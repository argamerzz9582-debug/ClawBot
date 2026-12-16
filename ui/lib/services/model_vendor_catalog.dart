/// Model manufacturer identification directory.
///
/// Refer to DEEIX-Chat's model-identity scheme: each vendor defines "almane" (precreciate/prefix matching)+
/// Regular mode (model ID text matching), identifying the priority as:
/// Model ID regular matches → ownedBy field → providerId field.
/// Directory order is group display order; aggregation parties such as openrouter / copilot are at the bottom.
/// Avoid grabbing specific manufacturers.
class ModelVendorInfo {
  const ModelVendorInfo({
    required this.key,
    required this.label,
    this.iconIsMonochrome = false,
    required this.aliases,
    required this.patterns,
  });

  /// Vendor unique identifier, as the group key and icon file name.
  final String key;

  /// Group title display name (English / brand name).
  final String label;

  /// Chinese display name; use [label] for empty time.

  /// Whether the icon is monochrome (colored by the subject text color when rendered).
  final bool iconIsMonochrome;

  /// Precise/presuppose matching aliases (for declaration fields such as ownedBy, providerId, etc.).
  final List<String> aliases;

  /// The regular of the model ID text matching.
  final List<RegExp> patterns;

  String get iconAsset => 'assets/provider_icons/$key.svg';

  //Return the display name by language.
}

RegExp _re(String source) => RegExp(source, caseSensitive: false);

class ModelVendorCatalog {
  ModelVendorCatalog._();

  /// Group key of unrecognized manufacturer.
  static const String otherGroupKey = 'other';

  static final List<ModelVendorInfo> vendors = [
    ModelVendorInfo(
      key: 'openai',
      label: 'OpenAI',
      iconIsMonochrome: true,
      aliases: const ['openai', 'chatgpt'],
      patterns: [
        _re(r'\bchatgpt\b'),
        _re(r'\bgpt(?:-[a-z0-9.]+)?\b'),
        _re(r'\bo[134]\b'),
        _re(r'\bcodex\b'),
        _re(r'\bdall-e\b'),
        _re(r'\bsora\b'),
        _re(r'\bwhisper\b'),
        _re(r'\bdavinci\b'),
      ],
    ),
    ModelVendorInfo(
      key: 'anthropic',
      label: 'Anthropic',
      iconIsMonochrome: true,
      aliases: const ['anthropic', 'claude'],
      patterns: [_re(r'\bclaude\b')],
    ),
    ModelVendorInfo(
      key: 'google',
      label: 'Google',
      aliases: const ['google', 'gemini', 'gemma', 'nano-banana'],
      patterns: [
        _re(r'\bnano-banana\b'),
        _re(r'\bgemini\b'),
        _re(r'\bgemma\b'),
        _re(r'\bimagen\b'),
        _re(r'\bveo\b'),
        _re(r'\blearnlm\b'),
      ],
    ),
    ModelVendorInfo(
      key: 'meta',
      label: 'Meta',
      aliases: const ['meta', 'llama', 'meta-llama'],
      patterns: [_re(r'\bllama\b'), _re(r'\bmeta[/-]')],
    ),
    ModelVendorInfo(
      key: 'microsoft',
      label: 'Microsoft',
      aliases: const ['microsoft', 'phi', 'azure'],
      patterns: [_re(r'\bphi(?:-[a-z0-9.]+)?\b'), _re(r'\bmicrosoft[/-]')],
    ),
    ModelVendorInfo(
      key: 'amazon',
      label: 'Amazon',
      aliases: const ['amazon', 'aws', 'bedrock', 'nova', 'titan'],
      patterns: [
        _re(r'\bnova\b'),
        _re(r'\btitan\b'),
        _re(r'\bbedrock\b'),
        _re(r'\bamazon[./-]'),
        _re(r'\baws[./-]'),
      ],
    ),
    ModelVendorInfo(
      key: 'nvidia',
      label: 'NVIDIA',
      aliases: const ['nvidia', 'nemotron'],
      patterns: [_re(r'\bnemotron\b'), _re(r'\bnvidia[/-]')],
    ),
    ModelVendorInfo(
      key: 'deepseek',
      label: 'DeepSeek',
      aliases: const ['deepseek'],
      patterns: [_re(r'\bdeepseek\b')],
    ),
    ModelVendorInfo(
      key: 'moonshot',
      label: 'Moonshot',
      aliases: const ['moonshot', 'moonshotai', 'kimi'],
      patterns: [_re(r'\bmoonshot\b'), _re(r'\bkimi\b')],
    ),
    ModelVendorInfo(
      key: 'zhipu',
      label: 'Zhipu',
      aliases: const ['zhipu', 'zhipuai', 'glm', 'chatglm', 'bigmodel'],
      patterns: [
        _re(r'\bglm(?:-[a-z0-9.]+)?\b'),
        _re(r'\bchatglm\b'),
        _re(r'\bcharglm\b'),
        _re(r'\bcogview\b'),
        _re(r'\bcogvideo\b'),
      ],
    ),
    ModelVendorInfo(
      key: 'minimax',
      label: 'MiniMax',
      aliases: const ['minimax'],
      patterns: [_re(r'\bminimax\b'), _re(r'\babab\b'), _re(r'\bhailuo\b')],
    ),
    ModelVendorInfo(
      key: 'bytedance',
      label: 'ByteDance',
      aliases: const ['bytedance', 'volcengine', 'doubao', 'seed'],
      patterns: [
        _re(r'\bdoubao\b'),
        _re(r'\bseed\b'),
        _re(r'\bseedream\b'),
        _re(r'\bseedance\b'),
        _re(r'\bbytedance\b'),
        _re(r'\bvolcengine\b'),
      ],
    ),
    ModelVendorInfo(
      key: 'tencent',
      label: 'Tencent',
      aliases: const ['tencent', 'hunyuan'],
      patterns: [_re(r'\bhunyuan\b'), _re(r'\btencent[/-]')],
    ),
    ModelVendorInfo(
      key: 'longcat',
      label: 'LongCat',
      aliases: const ['longcat'],
      patterns: [_re(r'\blongcat\b')],
    ),
    ModelVendorInfo(
      key: 'mistral',
      label: 'Mistral',
      aliases: const ['mistral', 'mistralai'],
      patterns: [
        _re(r'\bmistral\b'),
        _re(r'\bmixtral\b'),
        _re(r'\bministral\b'),
        _re(r'\bmagistral\b'),
        _re(r'\bcodestral\b'),
        _re(r'\bdevstral\b'),
        _re(r'\bpixtral\b'),
      ],
    ),
    ModelVendorInfo(
      key: 'alibaba',
      label: 'Alibaba',
      aliases: const [
        'alibaba',
        'dashscope',
        'qwen',
        'qwq',
        'qvq',
        'tongyi',
        'wanx',
      ],
      patterns: [
        _re(r'\bqwen'),
        _re(r'\bqwq\b'),
        _re(r'\bqvq\b'),
        _re(r'\btongyi\b'),
        _re(r'\bwanx\b'),
      ],
    ),
    ModelVendorInfo(
      key: 'xai',
      label: 'xAI',
      iconIsMonochrome: true,
      aliases: const ['xai', 'grok'],
      patterns: [_re(r'\bgrok\b')],
    ),
    ModelVendorInfo(
      key: 'xiaomi',
      label: 'Xiaomi',
      iconIsMonochrome: true,
      aliases: const ['xiaomi', 'mimo', 'xiaomimimo'],
      patterns: [_re(r'\bmimo\b'), _re(r'\bxiaomi\b')],
    ),
    ModelVendorInfo(
      key: 'iflytek',
      label: 'iFlytek',
      aliases: const ['iflytek', 'iflytekcloud', 'spark'],
      patterns: [_re(r'\bspark\b'), _re(r'\biflytek\b'), _re('\u{8baf}\u{98de}|\u{661f}\u{706b}')],
    ),
    ModelVendorInfo(
      key: 'stepfun',
      label: 'StepFun',
      aliases: const ['stepfun', 'step'],
      patterns: [
        _re(r'\bstep(?:-[a-z0-9.]+)?\b'),
        _re(r'\bstepfun\b'),
        _re('\u{9636}\u{8dc3}\u{661f}\u{8fb0}'),
      ],
    ),
    ModelVendorInfo(
      key: 'baichuan',
      label: 'Baichuan',
      aliases: const ['baichuan'],
      patterns: [_re(r'baichuan'), _re('\u{767e}\u{5ddd}')],
    ),
    ModelVendorInfo(
      key: 'baidu',
      label: 'Baidu',
      aliases: const ['baidu', 'ernie', 'wenxin', 'qianfan'],
      patterns: [
        _re(r'\bernie\b'),
        _re(r'\bwenxin\b'),
        _re(r'\bbaidu[/-]'),
        _re('\u{6587}\u{5fc3}|\u{767e}\u{5ea6}'),
      ],
    ),
    ModelVendorInfo(
      key: 'cohere',
      label: 'Cohere',
      aliases: const ['cohere'],
      patterns: [
        _re(r'\bcommand(?:-[a-z0-9.]+)?\b'),
        _re(r'\bcohere[/-]'),
        _re(r'\baya\b'),
      ],
    ),
    ModelVendorInfo(
      key: 'perplexity',
      label: 'Perplexity',
      aliases: const ['perplexity', 'pplx'],
      patterns: [_re(r'\bsonar\b'), _re(r'\bpplx\b'), _re(r'\bperplexity\b')],
    ),
    ModelVendorInfo(
      key: 'yi',
      label: '01.AI',
      aliases: const ['yi', '01-ai', '01ai', 'zeroone', 'lingyiwanwu'],
      patterns: [_re(r'\byi-'), _re('\u{96f6}\u{4e00}\u{4e07}\u{7269}')],
    ),
    ModelVendorInfo(
      key: 'internlm',
      label: 'InternLM',
      aliases: const ['internlm', 'intern'],
      patterns: [_re(r'\binternlm'), _re(r'\binternvl\b')],
    ),
    // The aggregator ranks last, avoiding the matching of specific manufacturers.
    ModelVendorInfo(
      key: 'openrouter',
      label: 'OpenRouter',
      iconIsMonochrome: true,
      aliases: const ['openrouter'],
      patterns: [_re(r'\bopenrouter\b')],
    ),
    ModelVendorInfo(
      key: 'copilot',
      label: 'GitHub Copilot',
      aliases: const ['copilot', 'github'],
      patterns: [_re(r'\bcopilot\b'), _re(r'\bgithub\b')],
    ),
  ];

  static final Map<String, ModelVendorInfo> _byKey = {
    for (final vendor in vendors) vendor.key: vendor,
  };

  static final Map<String, int> _orderByKey = {
    for (var i = 0; i < vendors.length; i++) vendors[i].key: i,
  };

  static ModelVendorInfo? byKey(String? key) {
    final normalized = key?.trim().toLowerCase() ?? '';
    if (normalized.isEmpty) return null;
    return _byKey[normalized];
  }

  /// Group sorting weights: The directory order is preferred, and the unrecognized (other) is final.
  static int orderOf(String key) {
    return _orderByKey[key.trim().toLowerCase()] ?? vendors.length;
  }

  /// Identify the manufacturer of the model.
  ///
  /// Priority: Model ID regular matching → [ownedBy] → [providerId] → [providerName],
  /// Declare that the field is matched by alias exact/presuppix, and then by regular match.
  static ModelVendorInfo? resolve(
    String modelId, {
    String? ownedBy,
    String? providerId,
    String? providerName,
  }) {
    final normalizedId = _normalize(modelId);
    final fromId = _findByText(normalizedId);
    if (fromId != null) {
      return fromId;
    }
    for (final declared in [
      _normalize(ownedBy),
      _normalize(providerId),
      _normalize(providerName),
    ]) {
      final match = _findByAlias(declared) ?? _findByText(declared);
      if (match != null) {
        return match;
      }
    }
    return null;
  }

  /// [resolve] packet packaging: Unrecognized return [otherGroupKey].
  static String groupKeyFor(
    String modelId, {
    String? ownedBy,
    String? providerId,
    String? providerName,
  }) {
    return resolve(
          modelId,
          ownedBy: ownedBy,
          providerId: providerId,
          providerName: providerName,
        )?.key ??
        otherGroupKey;
  }

  static String _normalize(String? value) {
    return value?.trim().toLowerCase() ?? '';
  }

  static ModelVendorInfo? _findByAlias(String value) {
    if (value.isEmpty) return null;
    for (final vendor in vendors) {
      for (final alias in vendor.aliases) {
        if (value == alias ||
            value.startsWith('$alias.') ||
            value.startsWith('$alias-')) {
          return vendor;
        }
      }
    }
    return null;
  }

  static ModelVendorInfo? _findByText(String value) {
    if (value.isEmpty) return null;
    for (final vendor in vendors) {
      if (vendor.patterns.any((pattern) => pattern.hasMatch(value))) {
        return vendor;
      }
    }
    return null;
  }
}
