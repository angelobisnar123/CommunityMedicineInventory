package com.example.communitymedicineinventory

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class MedicineAdapter(
    private var medicines: List<Medicine>,
    private val onItemClick: (Medicine) -> Unit
) : RecyclerView.Adapter<MedicineAdapter.MedicineViewHolder>() {

    companion object {
        private const val EXPIRATION_WARNING_DAYS = 30L
    }

    class MedicineViewHolder(itemView: View) :
        RecyclerView.ViewHolder(itemView) {

        val medicineName: TextView =
            itemView.findViewById(R.id.medicineName)

        val medicineSummary: TextView =
            itemView.findViewById(R.id.medicineSummary)

        val medicineStatus: TextView =
            itemView.findViewById(R.id.medicineStatus)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): MedicineViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_medicine, parent, false)

        return MedicineViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: MedicineViewHolder,
        position: Int
    ) {

        val medicine = medicines[position]

        holder.medicineName.text = medicine.name

        holder.medicineSummary.text =
            "${medicine.category} • ${medicine.quantity} ${medicine.unit}"

        val statuses = mutableListOf<String>()

        // Check stock quantity
        if (medicine.isLowStock()) {
            statuses.add("Low Stock")
        }

        // Check expiration date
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

        // Display all applicable statuses
        holder.medicineStatus.text =
            if (statuses.isEmpty()) {
                "Available"
            } else {
                statuses.joinToString(" • ")
            }

        holder.itemView.setOnClickListener {
            onItemClick(medicine)
        }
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

    override fun getItemCount(): Int = medicines.size

    fun updateList(newList: List<Medicine>) {
        medicines = newList
        notifyDataSetChanged()
    }
}
