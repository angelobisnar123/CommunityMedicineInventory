package com.example.communitymedicineinventory

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class DashboardActivity : AppCompatActivity() {

    private lateinit var welcomeText: TextView
    private lateinit var totalText: TextView
    private lateinit var lowStockText: TextView

    private lateinit var inventoryButton: Button
    private lateinit var stockAlertsButton: Button
    private lateinit var logoutButton: Button

    private var databaseListener: ValueEventListener? = null

    private var userRole: String = ""

    private val usersRef = FirebaseDatabase.getInstance(
        "https://communitymedicineinventory-default-rtdb.asia-southeast1.firebasedatabase.app"
    ).getReference("users")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        userRole = intent.getStringExtra("USER_ROLE") ?: ""

        // Check authorized staff roles
        if (
            userRole != "inventory_custodian" &&
            userRole != "health_worker"
        ) {
            Toast.makeText(
                this,
                "Unauthorized access.",
                Toast.LENGTH_LONG
            ).show()

            returnToLogin()
            return
        }

        // Check Firebase authentication
        if (FirebaseAuth.getInstance().currentUser == null) {
            returnToLogin()
            return
        }

        setContentView(R.layout.activity_dashboard)

        // Initialize views
        welcomeText = findViewById(R.id.welcomeText)
        totalText = findViewById(R.id.totalText)
        lowStockText = findViewById(R.id.lowStockText)

        inventoryButton = findViewById(R.id.inventoryButton)
        stockAlertsButton = findViewById(R.id.stockAlertsButton)
        logoutButton = findViewById(R.id.logoutButton)

        // Open Inventory
        inventoryButton.setOnClickListener {

            val intent = Intent(
                this,
                InventoryActivity::class.java
            )

            intent.putExtra("USER_ROLE", userRole)
            startActivity(intent)
        }

        // Open Stock Alerts
        stockAlertsButton.setOnClickListener {

            val intent = Intent(
                this,
                StockAlertsActivity::class.java
            )

            intent.putExtra("USER_ROLE", userRole)
            startActivity(intent)
        }

        // Logout
        logoutButton.setOnClickListener {

            FirebaseAuth.getInstance().signOut()
            returnToLogin()
        }
    }

    override fun onStart() {
        super.onStart()

        if (
            userRole != "inventory_custodian" &&
            userRole != "health_worker"
        ) {
            return
        }

        loadUserName()

        // Load medicine statistics
        databaseListener = MedicineRepository.observeAll(

            onDataChanged = { medicines ->

                totalText.text = medicines.size.toString()

                val lowStockCount =
                    medicines.count { it.isLowStock() }

                lowStockText.text =
                    lowStockCount.toString()
            },

            onError = { error ->

                Toast.makeText(
                    this,
                    error,
                    Toast.LENGTH_LONG
                ).show()
            }
        )
    }

    private fun loadUserName() {

        val uid = FirebaseAuth.getInstance()
            .currentUser?.uid

        if (uid.isNullOrBlank()) {
            welcomeText.text = "Welcome"
            return
        }

        usersRef.child(uid).get()
            .addOnSuccessListener { snapshot ->

                val firstName = snapshot.child("firstName")
                    .getValue(String::class.java) ?: ""

                val lastName = snapshot.child("lastName")
                    .getValue(String::class.java) ?: ""

                // Support older profiles
                val oldName = snapshot.child("name")
                    .getValue(String::class.java) ?: ""

                val fullName = if (
                    firstName.isNotBlank() ||
                    lastName.isNotBlank()
                ) {
                    "$firstName $lastName".trim()
                } else {
                    oldName
                }

                welcomeText.text = if (fullName.isNotBlank()) {
                    "Welcome $fullName"
                } else {
                    "Welcome"
                }
            }
            .addOnFailureListener { error ->

                Toast.makeText(
                    this,
                    "Unable to load profile: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    override fun onStop() {
        super.onStop()

        databaseListener?.let {
            MedicineRepository.removeListener(it)
        }

        databaseListener = null
    }

    private fun returnToLogin() {

        val intent = Intent(
            this,
            LoginActivity::class.java
        )

        intent.flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK

        startActivity(intent)
        finish()
    }
}
