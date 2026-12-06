import 'package:flutter/material.dart';
import 'screens/home_screen.dart';

void main() {
  runApp(const ASUStudentApp());
}

class ASUStudentApp extends StatelessWidget {
  const ASUStudentApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      debugShowCheckedModeBanner: false,
      title: 'ASU Student Companion',

      theme: ThemeData(
        useMaterial3: true,
        scaffoldBackgroundColor: const Color(0xFFF4F7FC),
      ),

      home: const HomePage(),
    );
  }
}