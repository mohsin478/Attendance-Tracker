package com.example.attendify

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView

// 1. The Data Container
data class Student(val email: String, val name: String, var isPresent: Boolean = false)

// 2. The Adapter
class StudentAdapter(context: Context, private val students: List<Student>) :
    ArrayAdapter<Student>(context, 0, students) {

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        var listItemView = convertView

        if (listItemView == null) {
            listItemView = LayoutInflater.from(context).inflate(R.layout.item_student_attendance, parent, false)
        }

        val currentStudent = getItem(position)

        val tvStudentName = listItemView!!.findViewById<TextView>(R.id.tvStudentName)
        val rgAttendance = listItemView.findViewById<RadioGroup>(R.id.rgAttendance)
        val rbPresent = listItemView.findViewById<RadioButton>(R.id.rbPresent)
        val rbAbsent = listItemView.findViewById<RadioButton>(R.id.rbAbsent)

        tvStudentName.text = currentStudent?.name

        // IMPORTANT: Clear the listener before setting the toggle, so scrolling doesn't cause glitches
        rgAttendance.setOnCheckedChangeListener(null)

        // Set the toggles based on current data (Absent is the default starting position)
        if (currentStudent?.isPresent == true) {
            rbPresent.isChecked = true
        } else {
            rbAbsent.isChecked = true
        }

        // Listen for the teacher tapping either the Present or Absent toggle
        rgAttendance.setOnCheckedChangeListener { _, checkedId ->
            // If they tapped the Present button, isPresent becomes true. Otherwise, it becomes false.
            currentStudent?.isPresent = (checkedId == R.id.rbPresent)
        }

        return listItemView
    }
}