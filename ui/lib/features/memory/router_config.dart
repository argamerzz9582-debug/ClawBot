import 'package:go_router/go_router.dart';
import 'pages/memory_center/memory_center_page.dart';

/// Memory module route configuration.
List<GoRoute> memoryRoutes = [
  GoRoute(
    path: '/memory/memory_center_page',
    name: 'memory/memory_center_page',
    builder: (context, state) {
      return MemoryCenterPage();
    },
  ),
];
