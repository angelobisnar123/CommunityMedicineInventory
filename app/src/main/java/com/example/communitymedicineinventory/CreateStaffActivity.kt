package com.example.communitymedicineinventory

import android.os.Bundle
import android.util.Patterns
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class CreateStaffActivity : AppCompatActivity() {

    private lateinit var staffFirstNameInput: EditText
    private lateinit var staffLastNameInput: EditText
    private lateinit var staffEmailInput: EditText
    private lateinit var staffPasswordInput: EditText
    private lateinit var roleSpinner: Spinner

    private lateinit var createStaffAccountButton: Button
    private lateinit var cancelCreateStaffButton: Button

    private lateinit var secondaryAuth: FirebaseAuth

    // Same Realtime Database URL as LoginActivity
    private val databaseUrl =
        "https://communitymedicineinventory-default-rtdb.asia-southeast1.firebasedatabase.app"

    private val database by lazy {
        FirebaseDatabase.getInstance(databaseUrl)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_create_staff)

        // Initialize inputs
        staffFirstNameInput =
            findViewById(R.id.staffFirstNameInput)

        staffLastNameInput =
            findViewById(R.id.staffLastNameInput)

        staffEmailInput =
            findViewById(R.id.staffEmailInput)

        staffPasswordInput =
            findViewById(R.id.staffPasswordInput)

        roleSpinner =
            findViewById(R.id.roleSpinner)

        createStaffAccountButton =
            findViewById(R.id.createStaffAccountButton)

        cancelCreateStaffButton =
            findViewById(R.id.cancelCreateStaffButton)

        // Staff roles
        val roles = listOf(
            "Inventory Custodian",
            "Health Worker"
        )

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            roles
        )

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        roleSpinner.adapter = adapter

        // Initialize separate Firebase Authentication
        try {
            val existingApp = FirebaseApp.getApps(this)
                .firstOrNull {
                    it.name == "StaffCreation"
                }

            val secondaryApp = existingApp
                ?: FirebaseApp.initializeApp(
                    this,
                    FirebaseApp.getInstance().options,
                    "StaffCreation"
                )

            if (secondaryApp == null) {
                showError("Unable to initialize Firebase.")
                finish()
                return
            }

            secondaryAuth =
                FirebaseAuth.getInstance(secondaryApp)

        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Firebase initialization failed: ${e.message}",
                Toast.LENGTH_LONG
            ).show()

            finish()
            return
        }

        // Create account button
        createStaffAccountButton.setOnClickListener {
            createStaffAccount()
        }

        // Cancel button
        cancelCreateStaffButton.setOnClickListener {
            finish()
        }
    }

    private fun createStaffAccount() {

        val firstName =
            staffFirstNameInput.text.toString().trim()

        val lastName =
            staffLastNameInput.text.toString().trim()

        val email =
            staffEmailInput.text.toString().trim()

        val password =
            staffPasswordInput.text.toString()

        // Validate first name
        if (firstName.isEmpty()) {
            staffFirstNameInput.error =
                "Enter first name"
            staffFirstNameInput.requestFocus()
            return
        }

        // Validate last name
        if (lastName.isEmpty()) {
            staffLastNameInput.error =
                "Enter last name"
            staffLastNameInput.requestFocus()
            return
        }

        // Validate email
        if (email.isEmpty()) {
            staffEmailInput.error =
                "Enter email address"
            staffEmailInput.requestFocus()
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            staffEmailInput.error =
                "Enter a valid email address"
            staffEmailInput.requestFocus()
            return
        }

        // Validate password
        if (password.isEmpty()) {
            staffPasswordInput.error =
                "Enter temporary password"
            staffPasswordInput.requestFocus()
            return
        }

        if (password.length < 8) {
            staffPasswordInput.error =
                "Password must be at least 8 characters"
            staffPasswordInput.requestFocus()
            return
        }

        // Assign role
        val role = when (
            roleSpinner.selectedItem.toString()
        ) {
            "Inventory Custodian" ->
                "inventory_custodian"

            "Health Worker" ->
                "health_worker"

            else -> {
                showError("Please select a valid staff role.")
                return
            }
        }

        // Get currently logged-in admin
        val adminUid = FirebaseAuth.getInstance()
            .currentUser?.uid

        if (adminUid.isNullOrBlank()) {
            showError(
                "Admin session not found. Please log in again."
            )
            return
        }

        // Prevent multiple submissions
        createStaffAccountButton.isEnabled = false
        createStaffAccountButton.text =
            "CREATING ACCOUNT..."

        // Create staff Firebase Authentication account
        secondaryAuth.createUserWithEmailAndPassword(
            email,
            password
        ).addOnSuccessListener { result ->

            val uid = result.user?.uid

            if (uid.isNullOrBlank()) {
                secondaryAuth.signOut()
                showError(
                    "Could not retrieve staff account ID."
                )
                return@addOnSuccessListener
            }

            createStaffAccountButton.text =
                "SAVING STAFF PROFILE..."

            // Staff profile
            val staffData = mapOf(
                "firstName" to firstName,
                "lastName" to lastName,
                "email" to email,
                "role" to role,
                "createdBy" to adminUid,
                "createdAt" to System.currentTimeMillis()
            )

            // Save staff profile to Realtime Database
            database.getReference("users")
                .child(uid)
                .setValue(staffData)
                .addOnSuccessListener {

                    secondaryAuth.signOut()

                    Toast.makeText(
                        this,
                        "$firstName $lastName account created successfully!",
                        Toast.LENGTH_LONG
                    ).show()

                    finish()
                }
                .addOnFailureListener { error ->

                    // Attempt to delete incomplete Auth account
                    result.user?.delete()

                    secondaryAuth.signOut()

                    showError(
                        "Account created, but profile saving failed: " +
                                (error.message
                                    ?: "Unknown database error")
                    )
                }

        }.addOnFailureListener { error ->

            secondaryAuth.signOut()

            showError(
                error.message
                    ?: "Failed to create staff account."
            )
        }
    }

    private fun showError(message: String) {

        createStaffAccountButton.isEnabled = true

        createStaffAccountButton.text =
            "CREATE STAFF ACCOUNT"

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_LONG
        ).show()
    }
}
