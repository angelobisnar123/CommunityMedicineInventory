package com.example.communitymedicineinventory

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class MedicineDetailsActivity : AppCompatActivity() {

    private lateinit var detailId: TextView
    private lateinit var detailName: TextView
    private lateinit var detailCategory: TextView
    private lateinit var detailQuantity: TextView
    private lateinit var detailMinimum: TextView
    private lateinit var detailExpiration: TextView
    private lateinit var detailStatus: TextView

    private lateinit var editMedicineButton: Button
    private lateinit var deleteMedicineButton: Button
    private lateinit var backToInventoryButton: Button

    private var medicineId = ""
    private var userRole = ""

    companion object {
        private const val EXPIRATION_WARNING_DAYS = 30L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        medicineId = intent.getStringExtra("MEDICINE_ID") ?: ""
        userRole = intent.getStringExtra("USER_ROLE") ?: ""

        if (
            userRole != "admin" &&
            userRole != "inventory_custodian" &&
            userRole != "health_worker"
        ) {
            Toast.makeText(
                this,
                "Unauthorized access.",
                Toast.LENGTH_LONG
            ).show()

            finish()
            return
        }

        setContentView(R.layout.activity_medicine_details)

        detailId = findViewById(R.id.detailId)
        detailName = findViewById(R.id.detailName)
        detailCategory = findViewById(R.id.detailCategory)
        detailQuantity = findViewById(R.id.detailQuantity)
        detailMinimum = findViewById(R.id.detailMinimum)
        detailExpiration = findViewById(R.id.detailExpiration)
        detailStatus = findViewById(R.id.detailStatus)

        editMedicineButton = findViewById(R.id.editMedicineButton)
        deleteMedicineButton = findViewById(R.id.deleteMedicineButton)
        backToInventoryButton = findViewById(R.id.backToInventoryButton)

        // Health Workers can only view medicine details.
        val canManageMedicine =
            userRole == "admin" || userRole == "inventory_custodian"

        editMedicineButton.visibility =
            if (canManageMedicine) View.VISIBLE else View.GONE

        deleteMedicineButton.visibility =
            if (canManageMedicine) View.VISIBLE else View.GONE

        editMedicineButton.setOnClickListener {

            if (!canManageMedicine) {
                Toast.makeText(
                    this,
                    "You do not have permission to edit medicines.",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            val intent = Intent(
                this,
                AddEditMedicineActivity::class.java
            )

            intent.putExtra("MEDICINE_ID", medicineId)
            intent.putExtra("USER_ROLE", userRole)

            startActivity(intent)
        }

        deleteMedicineButton.setOnClickListener {

            if (!canManageMedicine) {
                Toast.makeText(
                    this,
                    "You do not have permission to delete medicines.",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            confirmDeleteMedicine()
        }

        backToInventoryButton.setOnClickListener {
            finish()
        }
    }

    override fun onResume() {
        super.onResume()

        if (medicineId.isNotBlank()) {
            loadMedicine()
        }
    }

    private fun loadMedicine() {

        if (medicineId.isBlank()) {
            Toast.makeText(
                this,
                "Invalid medicine ID.",
                Toast.LENGTH_SHORT
            ).show()

            finish()
            return
        }

        MedicineRepository.getById(
            medicineId,

            onResult = { medicine ->

                if (medicine == null) {
                    Toast.makeText(
                        this,
                        "Medicine not found.",
                        Toast.LENGTH_SHORT
                    ).show()

                    finish()
                    return@getById
                }

                detailId.text = "Medicine ID: ${medicine.medicineId}"
                detailName.text = medicine.name
                detailCategory.text = medicine.category

                detailQuantity.text =
                    "${medicine.quantity} ${medicine.unit}"

                detailMinimum.text =
                    medicine.minimumStock.toString()

                detailExpiration.text = medicine.expirationDate

                // Check stock and expiration status.
                val statuses = mutableListOf<String>()

                if (medicine.isLowStock()) {
                    statuses.add("Low Stock")
                }

                val daysRemaining =
                    daysUntilExpiration(medicine.expirationDate)

                when {
                    daysRemaining != null && daysRemaining < 0 -> {
                        statuses.add("Expired")
                    }

                    daysRemaining != null &&
                            daysRemaining in 0..EXPIRATION_WARNING_DAYS -> {
                        statuses.add("Expiring Soon")
                    }
                }

                detailStatus.text =
                    if (statuses.isEmpty()) {
                        "Available"
                    } else {
                        statuses.joinToString(" • ")
                    }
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

    private fun daysUntilExpiration(
        expirationDate: String
    ): Long? {

        return try {

            val dateFormat = SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
            ).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }

            val expiration = dateFormat.parse(expirationDate)
                ?: return null

            val today = dateFormat.parse(
                dateFormat.format(Date())
            ) ?: return null

            TimeUnit.MILLISECONDS.toDays(
                expiration.time - today.time
            )

        } catch (e: Exception) {
            null
        }
    }

    private fun confirmDeleteMedicine() {

        AlertDialog.Builder(this)
            .setTitle("Delete Medicine")
            .setMessage(
                "Are you sure you want to permanently delete ${detailName.text}?"
            )
            .setPositiveButton("Delete") { _, _ ->

                deleteMedicineButton.isEnabled = false

                MedicineRepository.delete(
                    medicineId,

                    onSuccess = {

                        Toast.makeText(
                            this,
                            "Medicine deleted successfully.",
                            Toast.LENGTH_SHORT
                        ).show()

                        finish()
                    },

                    onError = { error ->

                        deleteMedicineButton.isEnabled = true

                        Toast.makeText(
                            this,
                            error,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
