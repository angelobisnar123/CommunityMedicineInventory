package com.example.communitymedicineinventory

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class StockAlertsActivity : AppCompatActivity() {

    private lateinit var stockAlertDescription: TextView
    private lateinit var stockAlertsRecyclerView: RecyclerView
    private lateinit var backToDashboardButton: Button

    private lateinit var adapter: MedicineAdapter

    private var databaseListener: ValueEventListener? = null
    private var userRole: String = ""

    companion object {
        private const val EXPIRATION_WARNING_DAYS = 30L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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

        setContentView(R.layout.activity_stock_alerts)

        stockAlertDescription =
            findViewById(R.id.stockAlertDescription)

        stockAlertsRecyclerView =
            findViewById(R.id.stockAlertsRecyclerView)

        backToDashboardButton =
            findViewById(R.id.backToDashboardButton)

        adapter = MedicineAdapter(emptyList()) { medicine ->

            val intent = Intent(
                this,
                MedicineDetailsActivity::class.java
            )

            intent.putExtra("MEDICINE_ID", medicine.medicineId)
            intent.putExtra("USER_ROLE", userRole)

            startActivity(intent)
        }

        stockAlertsRecyclerView.layoutManager =
            LinearLayoutManager(this)

        stockAlertsRecyclerView.adapter = adapter

        backToDashboardButton.setOnClickListener {
            finish()
        }
    }

    override fun onStart() {
        super.onStart()

        if (
            userRole != "admin" &&
            userRole != "inventory_custodian" &&
            userRole != "health_worker"
        ) {
            return
        }

        databaseListener = MedicineRepository.observeAll(

            onDataChanged = { medicines ->

                val lowStockMedicines =
                    medicines.filter { it.isLowStock() }

                val expiredMedicines =
                    medicines.filter {
                        val days = daysUntilExpiration(it.expirationDate)
                        days != null && days < 0
                    }

                val expiringSoonMedicines =
                    medicines.filter {
                        val days = daysUntilExpiration(it.expirationDate)
                        days != null &&
                                days in 0..EXPIRATION_WARNING_DAYS
                    }

                // Combine alerts without duplicate medicine records.
                val alertMedicines = (
                        lowStockMedicines +
                                expiringSoonMedicines +
                                expiredMedicines
                        ).distinctBy { it.medicineId }

                adapter.updateList(alertMedicines)

                stockAlertDescription.text =
                    """
                    Medicines requiring attention: ${alertMedicines.size}

                    Low Stock: ${lowStockMedicines.size}
                    Expiring Soon (within 30 days): ${expiringSoonMedicines.size}
                    Expired: ${expiredMedicines.size}
                    """.trimIndent()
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

    private fun daysUntilExpiration(expirationDate: String): Long? {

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

    override fun onStop() {
        super.onStop()

        databaseListener?.let {
            MedicineRepository.removeListener(it)
        }

        databaseListener = null
    }
}
