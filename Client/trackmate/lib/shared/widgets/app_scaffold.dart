import 'package:flutter/material.dart';

/// Wrapper scaffold for consistent layout across screens.
class AppScaffold extends StatelessWidget {
  const AppScaffold({
    super.key,
    required this.body,
    this.title,
    this.showAppBar = true,
  });

  final Widget body;
  final String? title;
  final bool showAppBar;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: showAppBar && title != null
          ? AppBar(
              title: Text(title!),
            )
          : null,
      body: SafeArea(
        child: body,
      ),
    );
  }
}
