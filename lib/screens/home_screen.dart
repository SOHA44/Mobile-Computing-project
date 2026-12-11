import 'package:flutter/material.dart';

import 'schedule_screen.dart';
import 'tasks_screen.dart';
import 'gpa_calc_screen.dart';

class HomePage extends StatefulWidget {
  const HomePage({super.key});

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  int selectedIndex = 0;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFFF4F7FC),

      appBar: AppBar(
        title: const Text("ASU Student Companion"),
        backgroundColor: const Color(0xFF7FA2D3),
        foregroundColor: Colors.white,
        centerTitle: true,
      ),

      body: selectedIndex == 0
          ? homePage()
          : selectedIndex == 1
          ? const ScheduleScreen()
          : selectedIndex == 2
          ? const TasksScreen()
          : const GpaScreen(),

      bottomNavigationBar: BottomNavigationBar(
        currentIndex: selectedIndex,

        onTap: (index) {
          setState(() {
            selectedIndex = index;
          });
        },

        selectedItemColor: const Color(0xFF7FA2D3),
        unselectedItemColor: Colors.grey,

        items: const [
          BottomNavigationBarItem(icon: Icon(Icons.home), label: "Home"),
          BottomNavigationBarItem(
            icon: Icon(Icons.calendar_month),
            label: "Schedule",
          ),
          BottomNavigationBarItem(icon: Icon(Icons.assignment), label: "Tasks"),
          BottomNavigationBarItem(icon: Icon(Icons.school), label: "GPA"),
        ],
      ),
    );
  }

  Widget homePage() {
    return SingleChildScrollView(
      padding: const EdgeInsets.all(20),

      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,

        children: [
          const Text(
            "Hello, Soha! 👋",
            style: TextStyle(fontSize: 26, fontWeight: FontWeight.bold),
          ),

          const SizedBox(height: 10),

          const Text(
            "Welcome to ASU Student Companion",
            style: TextStyle(color: Colors.grey),
          ),

          const SizedBox(height: 25),

          Container(
            width: double.infinity,
            padding: const EdgeInsets.all(20),

            decoration: BoxDecoration(
              color: const Color(0xFF7FA2D3),
              borderRadius: BorderRadius.circular(15),
            ),

            child: const Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  "Your University Life",
                  style: TextStyle(
                    color: Colors.white,
                    fontSize: 22,
                    fontWeight: FontWeight.bold,
                  ),
                ),

                SizedBox(height: 10),

                Text(
                  "Stay organized and manage your university tasks easily.",
                  style: TextStyle(color: Colors.white),
                ),
              ],
            ),
          ),

          const SizedBox(height: 25),

          const Text(
            "Quick Access",
            style: TextStyle(fontSize: 20, fontWeight: FontWeight.bold),
          ),

          const SizedBox(height: 15),

          menuItem(Icons.calendar_month, "My Schedule", const ScheduleScreen()),

          menuItem(Icons.assignment, "My Tasks", const TasksScreen()),

          menuItem(Icons.school, "GPA Calculator", const GpaScreen()),
        ],
      ),
    );
  }

  Widget menuItem(IconData icon, String title, Widget page) {
    return Card(
      child: ListTile(
        leading: Icon(icon, color: const Color(0xFF7FA2D3)),
        title: Text(title),
        trailing: const Icon(Icons.arrow_forward_ios),

        onTap: () {
          Navigator.push(
            context,
            MaterialPageRoute(builder: (context) => page),
          );
        },
      ),
    );
  }
}
