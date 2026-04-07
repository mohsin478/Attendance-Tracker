package com.example.attendify

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button
    private lateinit var dbHelper: DatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dbHelper = DatabaseHelper(this)

        // Inject our test users as soon as the app opens!
        dbHelper.insertDummyUsers()

        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        btnLogin = findViewById(R.id.btnLogin)

        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please enter both email and password", Toast.LENGTH_SHORT).show()
            } else {
                // HERE IS THE MAGIC: We ask the database to check the user
                // HERE IS THE MAGIC: We ask the database to check the user
                val role = dbHelper.checkUser(email, password)

                if (role != null) {
                    Toast.makeText(this, "Welcome $role", Toast.LENGTH_SHORT).show()

                    // NEW ROUTING LOGIC:
                    if (role == "Teacher") {
                        val intent = android.content.Intent(this, TeacherDashboardActivity::class.java)
                        startActivity(intent)
                        finish()
                    } else if (role == "Student") {
                        // NEW ROUTING: Open Student Dashboard and pass the email along!
                        val intent = android.content.Intent(this, StudentDashboardActivity::class.java)
                        intent.putExtra("USER_EMAIL", email) // This acts like a sticky note attached to the screen transition
                        startActivity(intent)
                        finish()
                    }

                } else {
                    // Login failed
                    Toast.makeText(this, "Invalid Email or Password", Toast.LENGTH_SHORT).show()
                }


            }
        }
    }
}
