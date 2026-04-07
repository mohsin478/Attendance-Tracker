package com.example.attendify

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class TeacherEditActivity : AppCompatActivity() {

    private lateinit var btnSelectDateEdit: Button
    private lateinit var spinnerSubjectEdit: Spinner
    private lateinit var btnLoadRecords: Button
    private lateinit var btnSaveChanges: Button
    private lateinit var listViewEdit: ListView
    private lateinit var dbHelper: DatabaseHelper

    private lateinit var studentList: ArrayList<Student>
    private lateinit var adapter: StudentAdapter
    private var selectedDateString: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_teacher_edit)

        btnSelectDateEdit = findViewById(R.id.btnSelectDateEdit)
        spinnerSubjectEdit = findViewById(R.id.spinnerSubjectEdit)
        btnLoadRecords = findViewById(R.id.btnLoadRecords)
        btnSaveChanges = findViewById(R.id.btnSaveChanges)
        listViewEdit = findViewById(R.id.listViewEdit)
        dbHelper = DatabaseHelper(this)

        // >>> FOOLPROOF SPINNER FIX: Force the text color to dark black <<<
        val subjects = arrayOf("Network Graphs", "Web Development", "Automation Testing", "Natural Language Processing")
        val spinnerAdapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, subjects) {
            override fun getView(position: Int, convertView: android.view.View?, parent: android.view.ViewGroup): android.view.View {
                val view = super.getView(position, convertView, parent) as android.widget.TextView
                view.setTextColor(android.graphics.Color.parseColor("#212121"))
                view.textSize = 16f
                return view
            }
        }
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerSubjectEdit.adapter = spinnerAdapter

        // Setup Default Date
        val calendar = Calendar.getInstance()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        selectedDateString = sdf.format(calendar.time)
        btnSelectDateEdit.text = selectedDateString

        // Date Picker Logic
        btnSelectDateEdit.setOnClickListener {
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)

            DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
                calendar.set(selectedYear, selectedMonth, selectedDay)
                selectedDateString = sdf.format(calendar.time)
                btnSelectDateEdit.text = selectedDateString
            }, year, month, day).show()
        }

        // Load the Table
        btnLoadRecords.setOnClickListener {
            loadEditableData()
        }

        // Save the Updates
        btnSaveChanges.setOnClickListener {
            updateDatabase()
        }
    }

    @SuppressLint("Range")
    private fun loadEditableData() {
        studentList = ArrayList()
        val db = dbHelper.readableDatabase
        val subjectId = spinnerSubjectEdit.selectedItemPosition + 1

        val cursorUsers = db.rawQuery("SELECT ${DatabaseHelper.COL_EMAIL}, ${DatabaseHelper.COL_NAME} FROM ${DatabaseHelper.TABLE_USERS} WHERE ${DatabaseHelper.COL_ROLE} = 'Student'", null)

        if (cursorUsers.moveToFirst()) {
            do {
                val email = cursorUsers.getString(cursorUsers.getColumnIndex(DatabaseHelper.COL_EMAIL))
                val name = cursorUsers.getString(cursorUsers.getColumnIndex(DatabaseHelper.COL_NAME))

                var isCurrentlyPresent = false
                val cursorAtt = db.rawQuery(
                    "SELECT ${DatabaseHelper.COL_ATT_STATUS} FROM ${DatabaseHelper.TABLE_ATTENDANCE} " +
                            "WHERE ${DatabaseHelper.COL_ATT_STUDENT_EMAIL} = ? AND ${DatabaseHelper.COL_ATT_DATE} = ? AND ${DatabaseHelper.COL_ATT_SUB_ID} = ?",
                    arrayOf(email, selectedDateString, subjectId.toString())
                )

                if (cursorAtt.moveToFirst()) {
                    val status = cursorAtt.getString(0)
                    if (status == "Present") isCurrentlyPresent = true
                }
                cursorAtt.close()

                studentList.add(Student(email, name, isCurrentlyPresent))
            } while (cursorUsers.moveToNext())
        }
        cursorUsers.close()

        adapter = StudentAdapter(this, studentList)
        listViewEdit.adapter = adapter
        Toast.makeText(this, "Records loaded!", Toast.LENGTH_SHORT).show()
    }

    private fun updateDatabase() {
        if (!::studentList.isInitialized || studentList.isEmpty()) {
            Toast.makeText(this, "Please load records first!", Toast.LENGTH_SHORT).show()
            return
        }

        val db = dbHelper.writableDatabase
        val subjectId = spinnerSubjectEdit.selectedItemPosition + 1

        for (student in studentList) {
            val status = if (student.isPresent) "Present" else "Absent"

            val checkCursor = db.rawQuery(
                "SELECT * FROM ${DatabaseHelper.TABLE_ATTENDANCE} WHERE ${DatabaseHelper.COL_ATT_STUDENT_EMAIL} = ? AND ${DatabaseHelper.COL_ATT_DATE} = ? AND ${DatabaseHelper.COL_ATT_SUB_ID} = ?",
                arrayOf(student.email, selectedDateString, subjectId.toString())
            )

            if (checkCursor.count > 0) {
                db.execSQL(
                    "UPDATE ${DatabaseHelper.TABLE_ATTENDANCE} SET ${DatabaseHelper.COL_ATT_STATUS} = '$status' " +
                            "WHERE ${DatabaseHelper.COL_ATT_STUDENT_EMAIL} = '${student.email}' AND ${DatabaseHelper.COL_ATT_DATE} = '$selectedDateString' AND ${DatabaseHelper.COL_ATT_SUB_ID} = $subjectId"
                )
            } else {
                db.execSQL(
                    "INSERT INTO ${DatabaseHelper.TABLE_ATTENDANCE} (${DatabaseHelper.COL_ATT_DATE}, ${DatabaseHelper.COL_ATT_STUDENT_EMAIL}, ${DatabaseHelper.COL_ATT_SUB_ID}, ${DatabaseHelper.COL_ATT_STATUS}) " +
                            "VALUES ('$selectedDateString', '${student.email}', $subjectId, '$status')"
                )
            }
            checkCursor.close()
        }

        Toast.makeText(this, "Database Updated Successfully!", Toast.LENGTH_LONG).show()
        finish()
    }
}