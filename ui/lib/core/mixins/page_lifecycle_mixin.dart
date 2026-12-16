import 'package:flutter/material.dart';
import 'package:ui/core/router/go_router_manager.dart';

//The page life cycle Mixin
/// 
/// Resolves an issue where WidgetsBindingObserver triggers all pages,
/// Only the currently visible page will respond to the onPageResumed callback
/// 
/// How to use:
/// ```dart
/// class MyPageState extends State<MyPage> 
///     with WidgetsBindingObserver, PageLifecycleMixin<MyPage> {
///   
///   @override
///   void onPageResumed() {
/// // The logic of the page when it is visible
///     _loadData();
///   }
///   
///   @override
///   void onPagePaused() {
/// // Logic when the page is not visible (optional)
///   }
/// }
/// ```
mixin PageLifecycleMixin<T extends StatefulWidget> 
    on State<T>, WidgetsBindingObserver 
    implements RouteAware {
  
  bool _isPageVisible = false;
  ModalRoute<dynamic>? _subscribedRoute;
  
  /// Call when the page is visible (from the background back to the foreground + the page at the top of the routing stack)
  void onPageResumed() {}
  
  /// Call when the page is not visible (optional implementation)
  void onPagePaused() {}

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
  }

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    // Register to RouteObserver
    final route = ModalRoute.of(context);
    if (route is PageRoute) {
      // Avoid duplicate subscriptions to different routes when dependencies change, resulting in an abnormality in the state of visibility
      if (_subscribedRoute != route) {
        if (_subscribedRoute != null) {
          GoRouterManager.routeObserver.unsubscribe(this);
        }
        _subscribedRoute = route;
        GoRouterManager.routeObserver.subscribe(this, route);
      }

      // Key: The subscription occurs after the route is already on the stack, RouteObserver will not re-send didPush
      // Therefore, it is necessary to actively synchronize the current visibility state once.
      _isPageVisible = route.isCurrent;
    }
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    if (_subscribedRoute != null) {
      GoRouterManager.routeObserver.unsubscribe(this);
      _subscribedRoute = null;
    }
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    // Trigger a callback only when the page is visible
    if (state == AppLifecycleState.resumed && _isPageVisible) {
      onPageResumed();
    } else if (state == AppLifecycleState.paused && _isPageVisible) {
      onPagePaused();
    }
  }

  // RouteAware callback: page to the foreground (push come in or from another page pop back)
  @override
  void didPush() {
    _isPageVisible = true;
  }

  @override
  void didPopNext() {
    _isPageVisible = true;
    // When returning from another page, if the application is in the foreground, trigger resume
    if (WidgetsBinding.instance.lifecycleState == AppLifecycleState.resumed) {
      onPageResumed();
    }
  }

  // RouteAware Callback: The page leaves the front desk (push to another page or pop)
  @override
  void didPushNext() {
    _isPageVisible = false;
    onPagePaused();
  }

  @override
  void didPop() {
    _isPageVisible = false;
  }
}
