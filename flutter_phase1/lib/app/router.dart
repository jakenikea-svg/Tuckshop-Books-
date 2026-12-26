import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../features/authentication/presentation/auth_placeholder_screen.dart';
import '../features/dashboard/presentation/home_screen.dart';
import '../features/debts/presentation/customer_account_screen.dart';
import '../features/debts/presentation/debts_screen.dart';
import '../features/more/presentation/more_screen.dart';
import '../features/reports/presentation/reports_screen.dart';
import '../features/sales/presentation/sell_screen.dart';
import '../features/stock/presentation/stock_screen.dart';
import '../shared/widgets/app_shell.dart';

abstract class AppRoutes {
  static const String home = '/home';
  static const String sell = '/sell';
  static const String debts = '/debts';
  static const String customerAccount = '/debts/customer/:customerId';
  static String customerAccountPath(String customerId) =>
      '/debts/customer/$customerId';
  static const String stock = '/stock';
  static const String reports = '/reports';
  static const String more = '/more';
  static const String auth = '/auth';
}

final _rootNavigatorKey = GlobalKey<NavigatorState>(debugLabel: 'root');

final appRouterProvider = Provider<GoRouter>((ref) {
  return GoRouter(
    navigatorKey: _rootNavigatorKey,
    initialLocation: AppRoutes.home,
    routes: [
      StatefulShellRoute.indexedStack(
        builder: (context, state, navigationShell) {
          return AppShell(navigationShell: navigationShell);
        },
        branches: [
          StatefulShellBranch(
            routes: [
              GoRoute(
                path: AppRoutes.home,
                builder: (context, state) => const HomeScreen(),
              ),
            ],
          ),
          StatefulShellBranch(
            routes: [
              GoRoute(
                path: AppRoutes.sell,
                builder: (context, state) => const SellScreen(),
              ),
            ],
          ),
          StatefulShellBranch(
            routes: [
              GoRoute(
                path: AppRoutes.stock,
                builder: (context, state) => const StockScreen(),
              ),
            ],
          ),
          StatefulShellBranch(
            routes: [
              GoRoute(
                path: AppRoutes.debts,
                builder: (context, state) => const DebtsScreen(),
              ),
            ],
          ),
          StatefulShellBranch(
            routes: [
              GoRoute(
                path: AppRoutes.more,
                builder: (context, state) => const MoreScreen(),
              ),
            ],
          ),
        ],
      ),
      GoRoute(
        path: AppRoutes.customerAccount,
        parentNavigatorKey: _rootNavigatorKey,
        builder: (context, state) => CustomerAccountScreen(
          customerId: state.pathParameters['customerId']!,
        ),
      ),
      GoRoute(
        path: AppRoutes.reports,
        parentNavigatorKey: _rootNavigatorKey,
        builder: (context, state) => const ReportsScreen(),
      ),
      GoRoute(
        path: AppRoutes.auth,
        parentNavigatorKey: _rootNavigatorKey,
        builder: (context, state) => const AuthPlaceholderScreen(),
      ),
    ],
  );
});
