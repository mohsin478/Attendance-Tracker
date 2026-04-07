package com.example.attendify

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "AttendifyDB.db"
        private const val DATABASE_VERSION = 1

        // 1. Users Table
        const val TABLE_USERS = "users"
        const val COL_EMAIL = "email"
        const val COL_NAME = "name"
        const val COL_PASSWORD = "password"
        const val COL_ROLE = "role"

        // 2. Subjects Table
        const val TABLE_SUBJECTS = "subjects"
        const val COL_SUB_ID = "subject_id"
        const val COL_SUB_NAME = "subject_name"

        // 3. Attendance Table
        const val TABLE_ATTENDANCE = "attendance"
        const val COL_ATT_ID = "attendance_id"
        const val COL_ATT_DATE = "date"
        const val COL_ATT_STUDENT_EMAIL = "student_email"
        const val COL_ATT_SUB_ID = "subject_id"
        const val COL_ATT_STATUS = "status"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createUsersTable = ("CREATE TABLE $TABLE_USERS ("
                + "$COL_EMAIL TEXT PRIMARY KEY,"
                + "$COL_NAME TEXT,"
                + "$COL_PASSWORD TEXT,"
                + "$COL_ROLE TEXT)")
        db.execSQL(createUsersTable)

        val createSubjectsTable = ("CREATE TABLE $TABLE_SUBJECTS ("
                + "$COL_SUB_ID INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "$COL_SUB_NAME TEXT)")
        db.execSQL(createSubjectsTable)

        val createAttendanceTable = ("CREATE TABLE $TABLE_ATTENDANCE ("
                + "$COL_ATT_ID INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "$COL_ATT_DATE TEXT,"
                + "$COL_ATT_STUDENT_EMAIL TEXT,"
                + "$COL_ATT_SUB_ID INTEGER,"
                + "$COL_ATT_STATUS TEXT)")
        db.execSQL(createAttendanceTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_USERS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_SUBJECTS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_ATTENDANCE")
        onCreate(db)
    }

    // ==========================================
    // NEW FUNCTIONS ADDED BELOW THIS LINE
    // ==========================================

    // 1. Function to insert dummy data
    fun insertDummyUsers() {
        val db = this.writableDatabase
        val cursor = db.rawQuery("SELECT * FROM $TABLE_USERS", null)
        if (cursor.count == 0) {
            // Teacher
            db.execSQL("INSERT INTO $TABLE_USERS ($COL_EMAIL, $COL_NAME, $COL_PASSWORD, $COL_ROLE) VALUES ('teacher@college.edu', 'Prof. Smith', 'pass123', 'Teacher')")

            // You (Student 1)
            db.execSQL("INSERT INTO $TABLE_USERS ($COL_EMAIL, $COL_NAME, $COL_PASSWORD, $COL_ROLE) VALUES ('rick@student.edu', 'Rick', 'pass123', 'Student')")

            // NEW: Student 2
            db.execSQL("INSERT INTO $TABLE_USERS ($COL_EMAIL, $COL_NAME, $COL_PASSWORD, $COL_ROLE) VALUES ('sam@student.edu', 'Sam', 'pass123', 'Student')")

            // NEW: Student 3
            db.execSQL("INSERT INTO $TABLE_USERS ($COL_EMAIL, $COL_NAME, $COL_PASSWORD, $COL_ROLE) VALUES ('maya@student.edu', 'Maya', 'pass123', 'Student')")
        }
        cursor.close()
    }

    // 2. Function to check if the email and password match
    fun checkUser(email: String, password: String): String? {
        val db = this.readableDatabase
        val cursor = db.rawQuery("SELECT $COL_ROLE FROM $TABLE_USERS WHERE $COL_EMAIL = ? AND $COL_PASSWORD = ?", arrayOf(email, password))

        var role: String? = null
        if (cursor.moveToFirst()) {
            role = cursor.getString(0)
        }
        cursor.close()
        return role
    }
}