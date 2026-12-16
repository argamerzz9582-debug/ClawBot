import 'dart:convert';

import 'package:flutter/cupertino.dart';
import 'package:flutter/material.dart' show MaterialPage;
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:ui/features/home/pages/main_navigation_page.dart';

import 'conversation_route_target.dart';
import 'go_router_config.dart';

import 'package:flutter/foundation.dart';

import 'logging_observer.dart';

import 'package:ui/services/method_channel_service.dart';
import 'package:ui/widgets/navigation/page_route.dart';
import 'package:ui/widgets/navigation/open_container.dart';

class RouteOptions {
  final bool noAnim;

  const RouteOptions({this.noAnim = false});

  Map<String, dynamic> toMap() {
    return {'noAnim': noAnim};
  }

  factory RouteOptions.fromMap(Map<String, dynamic>? map) {
    if (map == null) return const RouteOptions();
    return RouteOptions(noAnim: map['noAnim'] == true);
  }
}

//The GoRouter Router Manager
class GoRouterManager {
  static const String homeRoute = '/home/home';
  static const String chatRoute = '/home/chat';
  static final GlobalKey<NavigatorState> _rootNavigatorKey =
      GlobalKey<NavigatorState>();
  static final GlobalKey<NavigatorState> _shellNavigatorKey =
      GlobalKey<NavigatorState>();
  static String? _initialRoute;
  static bool _isSubEngine = false;

  /// Global RouteObserver for listening on the page life cycle
  static final RouteObserver<ModalRoute<void>> routeObserver =
      RouteObserver<ModalRoute<void>>();

  static void setInitialRoute(String? route) {
    print('[GoRouterManager] setInitialRoute: $route');
    _initialRoute = route;
  }

  static String? getInitialRoute() => _initialRoute;

  static void setSubEngine(bool isSubEngine) {
    _isSubEngine = isSubEngine;
  }

  static bool get isSubEngine => _isSubEngine;

  static GlobalKey<NavigatorState> get rootNavigatorKey => _rootNavigatorKey;

  static GlobalKey<NavigatorState> get shellNavigatorKey => _shellNavigatorKey;

  static Object? _wrapExtra(Object? extra, RouteOptions options) {
    if (extra is Map) {
      return {
        ...Map<String, dynamic>.from(extra),
        '_routeOptions': options.toMap(),
      };
    }
    // extra is not a map, return the original value directly, do not pack
    return extra;
  }

  static ({RouteOptions options, Object? data}) _parseExtra(Object? extra) {
    if (extra is! Map) {
      return (options: const RouteOptions(), data: extra);
    }

    final map = Map<String, dynamic>.from(extra);
    final optionsMap = map.remove('_routeOptions') as Map<String, dynamic>?;
    final options = RouteOptions.fromMap(optionsMap);

    return (options: options, data: map.isEmpty ? null : map);
  }

  static Page<dynamic> buildPage({
    required LocalKey key,
    required Widget child,
    RouteOptions options = const RouteOptions(),
    String? name,
  }) {
    if (options.noAnim) {
      return CustomTransitionPage(
        key: key,
        child: child,
        name: name,
        transitionDuration: Duration.zero,
        reverseTransitionDuration: Duration.zero,
        transitionsBuilder: (context, animation, secondaryAnimation, child) {
          return child;
        },
      );
    } else {
      return ClawBotPage(key: key, name: name, child: child);
    }
  }

  static GoRoute _wrapRoute(GoRoute route) {
    return GoRoute(
      path: route.path,
      name: route.name,
      redirect: route.redirect,
      routes: route.routes
          .map((r) => r is GoRoute ? _wrapRoute(r) : r)
          .toList(),
      pageBuilder: (context, state) {
        final parsed = _parseExtra(state.extra);
        final source = parsed.data is Map
            ? (parsed.data as Map)[clawbotContainerExtraKey]
            : null;

        Widget child;
        if (route.builder != null) {
          child = route.builder!(context, state);
        } else if (route.pageBuilder != null) {
          final page = route.pageBuilder!(context, state);
          if (source is! ClawBotContainerSource) return page;
          // Preserve each destination's existing route builder. The source
          // supplies presentation geometry, never a second navigation stack.
          final content = switch (page) {
            ClawBotPage page => page.child,
            CustomTransitionPage page => page.child,
            MaterialPage page => page.child,
            CupertinoPage page => page.child,
            _ => null,
          };
          if (content == null) return page;
          child = content;
        } else {
          child = const SizedBox.shrink();
        }

        if (source is ClawBotContainerSource && !parsed.options.noAnim) {
          return source.createPage(
            key: state.pageKey,
            name: route.name,
            child: child,
          );
        }
        return buildPage(
          key: state.pageKey,
          child: child,
          options: parsed.options,
          name: route.name,
        );
      },
    );
  }

  static Object? getRealExtra(Object? extra) {
    final parsed = _parseExtra(extra);
    return parsed.data;
  }

  static GoRouter createRouter(WidgetRef ref) {
    MethodChannelService.initialize();

    final wrappedRoutes = AppRouterConfig.getAllRoutes()
        .map(_wrapRoute)
        .toList();

    print('initialLocation: $_initialRoute');

    return GoRouter(
      navigatorKey: _rootNavigatorKey,
      initialLocation: _initialRoute ?? homeRoute,
      observers: [routeObserver, if (kDebugMode) LoggingRouterObserver()],
      routes: [
        GoRoute(
          path: '/',
          pageBuilder: (context, state) {
            final parsed = _parseExtra(state.extra);
            final child = _isSubEngine
                ? const SizedBox.shrink()
                : const MainNavigationPage();
            return buildPage(
              key: state.pageKey,
              child: child,
              options: parsed.options,
              name: '/', // Add root path name
            );
          },
        ),
        ...wrappedRoutes,
      ],
    );
  }

  //Convert queryParams to query string and splice it on the route
  static String _buildRouteWithQueryParams(
    String route,
    Map<String, dynamic>? queryParams,
  ) {
    if (queryParams == null || queryParams.isEmpty) {
      return route;
    }

    final uri = Uri.parse(route);
    final Map<String, String> queryStringMap = {};

    // traversal queryParams, converting complex objects to JSON strings
    queryParams.forEach((key, value) {
      if (value is Map || value is List) {
        queryStringMap[key] = jsonEncode(value);
      } else {
        queryStringMap[key] = value.toString();
      }
    });

    // Build a new URI and keep the original query parameters (if any)
    final newUri = uri.replace(
      queryParameters: {...uri.queryParameters, ...queryStringMap},
    );

    return newUri.toString();
  }

  static void go(
    String route, {
    Object? extra,
    Map<String, dynamic>? queryParams,
    RouteOptions? options,
  }) {
    print(
      '[GoRouterManager] go: $route, extra: $extra, queryParams: $queryParams, options: $options',
    );
    print('[GoRouterManager] go call stack: ${StackTrace.current}');
    final context = _rootNavigatorKey.currentContext;
    if (context != null) {
      final finalRoute = resolveHomeRoute(
        _buildRouteWithQueryParams(route, queryParams),
        extra: extra,
      );
      final wrappedExtra = _wrapExtra(extra, options ?? const RouteOptions());
      GoRouter.of(context).go(finalRoute, extra: wrappedExtra);
    }
  }

  static void clearAndNavigateTo(
    String route, {
    Object? extra,
    Map<String, dynamic>? queryParams,
    RouteOptions? options,
  }) {
    print(
      '[GoRouterManager] clearAndNavigateTo: $route, extra: $extra, queryParams: $queryParams, options: $options',
    );
    print('[GoRouterManager] clearAndNavigateTo call stack: ${StackTrace.current}');
    final context = _rootNavigatorKey.currentContext;
    if (context != null) {
      final finalRoute = resolveHomeRoute(
        _buildRouteWithQueryParams(route, queryParams),
        extra: extra,
      );
      final wrappedExtra = _wrapExtra(extra, options ?? const RouteOptions());
      GoRouter.of(context).go(finalRoute, extra: wrappedExtra);
    }
  }

  static void push(
    String route, {
    Object? extra,
    Map<String, dynamic>? queryParams,
    RouteOptions? options,
  }) {
    final context = _rootNavigatorKey.currentContext;
    print(
      '[GoRouterManager] push route: $route, extra: $extra, queryParams: $queryParams, options: $options',
    );
    print('[GoRouterManager] push context: $context');
    if (context != null) {
      final finalRoute = resolveHomeRoute(
        _buildRouteWithQueryParams(route, queryParams),
        extra: extra,
      );
      final wrappedExtra = _wrapExtra(extra, options ?? const RouteOptions());
      if (Uri.parse(finalRoute).path == chatRoute) {
        _pushChatDestination(GoRouter.of(context), finalRoute, wrappedExtra);
        return;
      }
      GoRouter.of(context).push(finalRoute, extra: wrappedExtra);
    }
  }

  /// push and wait for the return result, support.then() callback
  static Future<T?> pushForResult<T>(
    String route, {
    Object? extra,
    Map<String, dynamic>? queryParams,
    RouteOptions? options,
  }) async {
    final context = _rootNavigatorKey.currentContext;
    print(
      '[GoRouterManager] push route(for result): $route, extra: $extra, queryParams: $queryParams, options: $options',
    );
    print('[GoRouterManager] push context: $context');
    if (context != null) {
      final finalRoute = resolveHomeRoute(
        _buildRouteWithQueryParams(route, queryParams),
        extra: extra,
      );
      final wrappedExtra = _wrapExtra(extra, options ?? const RouteOptions());
      if (Uri.parse(finalRoute).path == chatRoute) {
        return _pushChatDestination<T>(
          GoRouter.of(context),
          finalRoute,
          wrappedExtra,
        );
      }
      return GoRouter.of(context).push<T>(finalRoute, extra: wrappedExtra);
    }
    return null;
  }

  static void pop([Object? result]) {
    print('[GoRouterManager] pop: $result');
    final context = _rootNavigatorKey.currentContext;
    if (context != null && context.canPop()) {
      context.pop(result);
    }
  }

  /// Replace the current route (pop and push first) to avoid the accumulation of the routing stack
  static void pushReplacement(
    String route, {
    Object? extra,
    Map<String, dynamic>? queryParams,
    RouteOptions? options,
  }) {
    final context = _rootNavigatorKey.currentContext;
    print(
      '[GoRouterManager] pushReplacement route: $route, extra: $extra, queryParams: $queryParams, options: $options',
    );
    if (context != null) {
      final finalRoute = resolveHomeRoute(
        _buildRouteWithQueryParams(route, queryParams),
        extra: extra,
      );
      final wrappedExtra = _wrapExtra(extra, options ?? const RouteOptions());
      GoRouter.of(context).pushReplacement(finalRoute, extra: wrappedExtra);
    }
  }

  static bool canPop() {
    final context = _rootNavigatorKey.currentContext;
    final canPop = context?.canPop() ?? false;
    print('[GoRouterManager] canPop: $canPop');
    return canPop;
  }

  /// Keeps old home links carrying a thread target compatible without
  /// redirecting ordinary launches away from the conversation list.
  static String resolveHomeRoute(String route, {Object? extra}) {
    final uri = Uri.parse(route);
    if (uri.path == homeRoute &&
        parseConversationRouteTarget(uri, extra) != null) {
      return uri.replace(path: chatRoute).toString();
    }
    return route;
  }

  static Future<T?> _pushChatDestination<T>(
    GoRouter router,
    String route,
    Object? extra,
  ) {
    final matches = router.routerDelegate.currentConfiguration.matches;
    final hasChat = matches.any(
      (match) =>
          match.route is GoRoute && (match.route as GoRoute).path == chatRoute,
    );
    if (!hasChat) {
      return router.push<T>(route, extra: extra);
    }

    // A chat can be covered by settings, history or an Agent session picker.
    // Return to that existing owner, then update its target through
    // ChatPage.didUpdateWidget instead of stacking a second chat owner.
    _rootNavigatorKey.currentState?.popUntil(
      (route) => route.settings.name == 'home/chat' || route.isFirst,
    );
    return router.replace<T>(route, extra: extra);
  }

  /// Reset back to the home page and jump to the specified route
  /// If the target route is the home page, only clearAndNavigateTo is executed, no longer push
  static void resetToHomeAndPush(
    String route, {
    Object? extra,
    Map<String, dynamic>? queryParams,
    RouteOptions? options,
  }) {
    final context = _rootNavigatorKey.currentContext;
    print(
      '[GoRouterManager] resetToHomeAndPush route: $route, extra: $extra, queryParams: $queryParams, options: $options',
    );
    if (context == null) return;

    final finalRoute = resolveHomeRoute(
      _buildRouteWithQueryParams(route, queryParams),
      extra: extra,
    );

    // The list is the root; explicit chat/native destinations retain a
    // separate page above it so back returns to the same conversation list.
    if (Uri.parse(finalRoute).path == homeRoute) {
      print(
        '[GoRouterManager] resetToHomeAndPush: target is home, only clearAndNavigateTo',
      );
      clearAndNavigateTo(finalRoute, extra: extra, options: options);
      return;
    }

    // 1. Go back to the front page.
    clearAndNavigateTo(homeRoute);

    // 2. pushes into new page in the next frame
    WidgetsBinding.instance.addPostFrameCallback((_) {
      // Re-get the context because the page may have changed
      final currentContext = _rootNavigatorKey.currentContext;
      if (currentContext != null) {
        final wrappedExtra = _wrapExtra(extra, options ?? const RouteOptions());
        GoRouter.of(currentContext).push(finalRoute, extra: wrappedExtra);
      }
    });
  }
}
