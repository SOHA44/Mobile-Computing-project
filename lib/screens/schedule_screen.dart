
import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'dart:convert';

class ScheduleScreen extends StatefulWidget {
  const ScheduleScreen({super.key});
  

  @override
  State<ScheduleScreen> createState() => _ScheduleScreenState();
}

class _ScheduleScreenState extends State<ScheduleScreen> {
    TextEditingController subjectController = TextEditingController();

  TextEditingController timeController = TextEditingController();

  TextEditingController roomController = TextEditingController();

  String selectedDay = 'Sunday';

  List<Map<String, String>> lectures = [];
  Future<void> saveLectures() async {
  final prefs = await SharedPreferences.getInstance();

  String encodedLectures = jsonEncode(lectures);

  await prefs.setString('lectures', encodedLectures);
}

Future<void> loadLectures() async {
  final prefs = await SharedPreferences.getInstance();

  String? savedLectures = prefs.getString('lectures');

  if (savedLectures != null) {
    List decodedLectures = jsonDecode(savedLectures);

    setState(() {
      lectures = decodedLectures
          .map((lecture) => Map<String, String>.from(lecture))
          .toList();
    });
  }
}
  void addLecture() {
  if (subjectController.text.isEmpty ||
      timeController.text.isEmpty ||
      roomController.text.isEmpty) {
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(
        content: Text('Please fill all fields'),
      ),
    );
    return;
  }

  setState(() {
    lectures.add({
      'subject': subjectController.text,
      'day': selectedDay,
      'time': timeController.text,
      'room': roomController.text,
      
    });
  });

  subjectController.clear();
  timeController.clear();
  roomController.clear();
  saveLectures();
}
@override
void initState() {
  super.initState();
  loadLectures();
}
  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('My Schedule'),
        backgroundColor: const Color(0xFF7FA2D3),
      ),
     
body: Padding(
  padding: const EdgeInsets.all(20),

  child: Column(
    children: [
      TextField(
        controller: subjectController,
        decoration: const InputDecoration(
          labelText: 'Subject Name',
          border: OutlineInputBorder(),
          prefixIcon: Icon(Icons.book),
        ),
      ),

      const SizedBox(height: 15),

      DropdownButtonFormField<String>(
        value: selectedDay,
        decoration: const InputDecoration(
          labelText: 'Select Day',
          border: OutlineInputBorder(),
        ),
        items: [
          'Sunday',
          'Monday',
          'Tuesday',
          'Wednesday',
          'Thursday',
          'Friday',
          'Saturday',
        ].map((day) {
          return DropdownMenuItem(
            value: day,
            child: Text(day),
          );
        }).toList(),
        onChanged: (value) {
          setState(() {
            selectedDay = value!;
          });
        },
      ),

      const SizedBox(height: 15),

      TextField(
        controller: timeController,
        decoration: const InputDecoration(
          labelText: 'Lecture Time',
          border: OutlineInputBorder(),
          prefixIcon: Icon(Icons.access_time),
        ),
      ),

      const SizedBox(height: 15),

      TextField(
        controller: roomController,
        decoration: const InputDecoration(
          labelText: 'Room',
          border: OutlineInputBorder(),
          prefixIcon: Icon(Icons.location_on),
        ),
      ),
      const SizedBox(height: 20),

SizedBox(
  width: double.infinity,
  child: ElevatedButton.icon(
    onPressed: addLecture,
    icon: const Icon(Icons.add),
    label: const Text('Add Lecture'),
    style: ElevatedButton.styleFrom(
      backgroundColor: const Color(0xFF7FA2D3),
      foregroundColor: Colors.white,
      padding: const EdgeInsets.all(15),
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(12),
      ),
    ),
  ),
),
const SizedBox(height: 20),

const Text(
  'My Lectures',
  style: TextStyle(
    fontSize: 20,
    fontWeight: FontWeight.bold,
  ),
),

const SizedBox(height: 10),

Expanded(
  child: lectures.isEmpty
      ? const Center(
          child: Text(
            'No lectures added yet',
            style: TextStyle(color: Colors.grey),
          ),
        )
      : ListView.builder(
          itemCount: lectures.length,
          itemBuilder: (context, index) {
            final lecture = lectures[index];

            return Card(
              margin: const EdgeInsets.only(bottom: 10),
              child: ListTile(
                leading: const CircleAvatar(
                  backgroundColor: Color(0xFF7FA2D3),
                  child: Icon(Icons.book, color: Colors.white),
                ),
                title: Text(lecture['subject']!),
                subtitle: Text(
                  '${lecture['day']} | ${lecture['time']}\nRoom: ${lecture['room']}',
                ),
                isThreeLine: true,
              ),
            );
          },
        ),
),
    ],
  ),
),

    );
  }
}
