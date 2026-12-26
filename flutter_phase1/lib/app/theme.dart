import 'package:flutter/material.dart';

/// Crisp Fintech Emerald design system for Tuckshop Books.
/// High contrast, generous touch targets, separated USD / ZiG currency tokens,
/// and calm neutral surfaces suitable for small tuckshop owners on Android.
class AppTheme {
  const AppTheme._();

  // Brand & action palette
  static const Color primaryEmerald = Color(0xFF065F46);
  static const Color heroEmeraldEnd = Color(0xFF032C26);
  static const Color emeraldMid = Color(0xFF059669);
  static const Color emeraldContainer = Color(0xFFD1FAE5);
  static const Color emeraldBright = Color(0xFF34D399);

  // Semantic accents
  static const Color mobileBlue = Color(0xFF0369A1);
  static const Color zigAmber = Color(0xFFB45309);
  static const Color zigAmberText = Color(0xFF92400E);
  static const Color zigTint = Color(0xFFFEF3C7);
  static const Color zigHeroStart = Color(0xFF78350F);
  static const Color zigHeroEnd = Color(0xFF3B1B08);

  static const Color positiveGreen = Color(0xFF047857);
  static const Color warningAmber = Color(0xFFB45309);
  static const Color dangerRed = Color(0xFFB91C1C);

  // Light neutral surfaces
  static const Color lightBackground = Color(0xFFF4F6F5);
  static const Color lightSurface = Color(0xFFFFFFFF);
  static const Color lightSurfaceVariant = Color(0xFFEEF2F0);
  static const Color lightBorder = Color(0xFFE2E8E5);
  static const Color lightInk = Color(0xFF0F1715);
  static const Color lightInkSecondary = Color(0xFF475551);

  // Dark neutral surfaces
  static const Color darkBackground = Color(0xFF0B1110);
  static const Color darkSurface = Color(0xFF131C1A);
  static const Color darkSurfaceVariant = Color(0xFF1C2825);
  static const Color darkBorder = Color(0xFF283834);
  static const Color darkInk = Color(0xFFF1F5F3);

  static ThemeData get lightTheme {
    final scheme = ColorScheme.fromSeed(
      seedColor: primaryEmerald,
      brightness: Brightness.light,
      primary: primaryEmerald,
      onPrimary: Colors.white,
      primaryContainer: emeraldContainer,
      secondary: const Color(0xFF0F766E),
      tertiary: mobileBlue,
      surface: lightSurface,
      error: dangerRed,
    );

    return ThemeData(
      useMaterial3: true,
      colorScheme: scheme,
      scaffoldBackgroundColor: lightBackground,
      appBarTheme: const AppBarTheme(
        backgroundColor: lightBackground,
        foregroundColor: lightInk,
        elevation: 0,
        scrolledUnderElevation: 0,
        centerTitle: false,
      ),
      cardTheme: CardThemeData(
        color: lightSurface,
        elevation: 0,
        margin: EdgeInsets.zero,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(18),
          side: const BorderSide(color: lightBorder),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: lightSurface,
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(14),
          borderSide: const BorderSide(color: lightBorder),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(14),
          borderSide: const BorderSide(color: lightBorder),
        ),
      ),
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: lightSurface,
        indicatorColor: emeraldContainer,
        labelBehavior: NavigationDestinationLabelBehavior.alwaysShow,
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          backgroundColor: primaryEmerald,
          foregroundColor: Colors.white,
          minimumSize: const Size(48, 52),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(14),
          ),
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          minimumSize: const Size(48, 48),
          side: const BorderSide(color: lightBorder),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(14),
          ),
        ),
      ),
    );
  }

  static ThemeData get darkTheme {
    final scheme = ColorScheme.fromSeed(
      seedColor: primaryEmerald,
      brightness: Brightness.dark,
      primary: emeraldBright,
      onPrimary: const Color(0xFF022C22),
      secondary: const Color(0xFF2DD4BF),
      tertiary: const Color(0xFF38BDF8),
      surface: darkSurface,
      error: const Color(0xFFFCA5A5),
    );

    return ThemeData(
      useMaterial3: true,
      colorScheme: scheme,
      scaffoldBackgroundColor: darkBackground,
      appBarTheme: const AppBarTheme(
        backgroundColor: darkBackground,
        foregroundColor: darkInk,
        elevation: 0,
        scrolledUnderElevation: 0,
        centerTitle: false,
      ),
      cardTheme: CardThemeData(
        color: darkSurface,
        elevation: 0,
        margin: EdgeInsets.zero,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(18),
          side: const BorderSide(color: darkBorder),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: darkSurface,
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(14),
          borderSide: const BorderSide(color: darkBorder),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(14),
          borderSide: const BorderSide(color: darkBorder),
        ),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          minimumSize: const Size(48, 52),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(14),
          ),
        ),
      ),
    );
  }
}

/// Simple responsive breakpoint matching Material 3 compact/medium layout classes.
extension ResponsiveContext on BuildContext {
  bool get isWideScreen => MediaQuery.sizeOf(this).width >= 600;
}
