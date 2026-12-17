import 'package:flutter/material.dart';

class GpaScreen extends StatefulWidget {
  const GpaScreen({super.key});

  @override
  State<GpaScreen> createState() => _GpaScreenState();
}

class _GpaScreenState extends State<GpaScreen> {

  final TextEditingController courseController = TextEditingController();
  final TextEditingController creditController = TextEditingController();

  String selectedGrade = 'A';

  double gpa = 0.0;

  final Map<String, double> grades = {
    'A+': 4.0,
    'A': 4.0,
    'A-': 3.7,
    'B+': 3.3,
    'B': 3.0,
    'B-': 2.7,
    'C+': 2.3,
    'C': 2.0,
    'D': 1.0,
    'F': 0.0,
  };

  List<Map<String, dynamic>> courses = [];

  void addCourse() {
    String name = courseController.text.trim();
    int? credits = int.tryParse(creditController.text);

    if (name.isEmpty || credits == null || credits <= 0) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Please enter valid course information')),
      );
      return;
    }

    setState(() {
      courses.add({
        'name': name,
        'credits': credits,
        'grade': selectedGrade,
        'points': grades[selectedGrade],
      });

      calculateGPA();
    });

    courseController.clear();
    creditController.clear();
  }

  void calculateGPA() {
    double totalPoints = 0;
    int totalCredits = 0;

    for (var course in courses) {
      totalPoints += course['points'] * course['credits'];
      totalCredits += course['credits'] as int;
    }

    gpa = totalCredits == 0 ? 0 : totalPoints / totalCredits;
  }

  void deleteCourse(int index) {
    setState(() {
      courses.removeAt(index);
      calculateGPA();
    });
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('GPA Calculator'),
        centerTitle: true,
      ),

      body: Padding(
        padding: const EdgeInsets.all(16),

        child: Column(
          children: [

            // GPA Result
            Card(
              elevation: 3,
              child: Container(
                width: double.infinity,
                padding: const EdgeInsets.all(25),
                child: Column(
                  children: [
                    const Text(
                      'Your GPA',
                      style: TextStyle(fontSize: 18),
                    ),

                    const SizedBox(height: 10),

                    Text(
                      gpa.toStringAsFixed(2),
                      style: const TextStyle(
                        fontSize: 40,
                        fontWeight: FontWeight.bold,
                        color: Color(0xFF7FA2D3),
                      ),
                    ),
                  ],
                ),
              ),
            ),

            const SizedBox(height: 20),

            // Course Name
            TextField(
              controller: courseController,
              decoration: const InputDecoration(
                labelText: 'Course Name',
                border: OutlineInputBorder(),
              ),
            ),

            const SizedBox(height: 12),

            // Credit Hours
            TextField(
              controller: creditController,
              keyboardType: TextInputType.number,
              decoration: const InputDecoration(
                labelText: 'Credit Hours',
                border: OutlineInputBorder(),
              ),
            ),

            const SizedBox(height: 12),

            // Grade Selection
            DropdownButtonFormField<String>(
              initialValue: selectedGrade,
              decoration: const InputDecoration(
                labelText: 'Grade',
                border: OutlineInputBorder(),
              ),
              items: grades.keys.map((grade) {
                return DropdownMenuItem(
                  value: grade,
                  child: Text(grade),
                );
              }).toList(),
              onChanged: (value) {
                setState(() {
                  selectedGrade = value!;
                });
              },
            ),

            const SizedBox(height: 15),

            // Add Course Button
            SizedBox(
              width: double.infinity,
              child: ElevatedButton(
                onPressed: addCourse,
                child: const Text('Add Course'),
              ),
            ),

            const SizedBox(height: 20),

            const Align(
              alignment: Alignment.centerLeft,
              child: Text(
                'My Courses',
                style: TextStyle(
                  fontSize: 20,
                  fontWeight: FontWeight.bold,
                ),
              ),
            ),

            const SizedBox(height: 10),

            // Courses List
            Expanded(
              child: courses.isEmpty
                  ? const Center(
                      child: Text('No courses added yet'),
                    )
                  : ListView.builder(
                      itemCount: courses.length,
                      itemBuilder: (context, index) {
                        final course = courses[index];

                        return Card(
                          child: ListTile(
                            title: Text(course['name']),
                            subtitle: Text(
                              '${course['credits']} Credits | Grade: ${course['grade']}',
                            ),
                            trailing: IconButton(
                              icon: const Icon(
                                Icons.delete,
                                color: Colors.red,
                              ),
                              onPressed: () => deleteCourse(index),
                            ),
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

  @override
  void dispose() {
    courseController.dispose();
    creditController.dispose();
    super.dispose();
  }
}
