package pk.smarttailor.app

import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import androidx.room.withTransaction

/**
 * Owner-scoped cloud backup. Each signed-in Google account can access only its own
 * backup object when the matching Firebase Storage rules are deployed.
 */
object FirebaseCloudBackup {
    private const val MAX_BACKUP_BYTES = 20L * 1024L * 1024L

    suspend fun upload(db: SmartTailorDatabase, uid: String) {
        require(uid.isNotBlank()) { "Sign in before creating a cloud backup." }
        val dao = db.dao()
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("backupCreatedAt", System.currentTimeMillis())
        root.put("customers", JSONArray(dao.allCustomers().map {
            JSONObject().put("id",it.id).put("name",it.name).put("fatherName",it.fatherName)
                .put("phone",it.phone).put("whatsapp",it.whatsapp).put("address",it.address)
                .put("city",it.city).put("notes",it.notes).put("createdAt",it.createdAt)
        }))
        root.put("measurements", JSONArray(dao.allMeasurements().map {
            JSONObject().put("id",it.id).put("customerId",it.customerId).put("gender",it.gender)
                .put("garment",it.garment).put("chest",it.chest).put("waist",it.waist)
                .put("hip",it.hip).put("shoulder",it.shoulder).put("sleeve",it.sleeve)
                .put("shirtLength",it.shirtLength).put("neck",it.neck).put("inseam",it.inseam)
                .put("trouserLength",it.trouserLength).put("armhole",it.armhole)
                .put("notes",it.notes).put("measuredAt",it.measuredAt)
        }))
        root.put("orders", JSONArray(dao.allOrders().map {
            JSONObject().put("id",it.id).put("customerId",it.customerId).put("garment",it.garment)
                .put("fabric",it.fabric).put("quantity",it.quantity).put("total",it.total)
                .put("advance",it.advance).put("deliveryAt",it.deliveryAt).put("status",it.status)
                .put("notes",it.notes).put("createdAt",it.createdAt)
        }))
        root.put("payments", JSONArray(dao.allPayments().map {
            JSONObject().put("id",it.id).put("orderId",it.orderId).put("amount",it.amount)
                .put("method",it.method).put("note",it.note).put("paidAt",it.paidAt)
        }))
        root.put("expenses", JSONArray(dao.allExpenses().map {
            JSONObject().put("id",it.id).put("title",it.title).put("amount",it.amount)
                .put("category",it.category).put("spentAt",it.spentAt)
        }))
        root.put("inventory", JSONArray(dao.allStock().map {
            JSONObject().put("id",it.id).put("name",it.name).put("quantity",it.quantity)
                .put("unit",it.unit).put("cost",it.cost).put("notes",it.notes)
        }))
        val bytes = root.toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_BACKUP_BYTES) { "Backup is larger than 20 MB." }
        FirebaseStorage.getInstance().reference
            .child("owners/$uid/smart-tailor-backup.json")
            .putBytes(bytes, StorageMetadata.Builder().setContentType("application/json").build()).await()
    }

    suspend fun restore(db: SmartTailorDatabase, uid: String) {
        require(uid.isNotBlank()) { "Sign in before restoring a cloud backup." }
        val bytes = FirebaseStorage.getInstance().reference
            .child("owners/$uid/smart-tailor-backup.json")
            .getBytes(MAX_BACKUP_BYTES).await()
        val root = JSONObject(String(bytes, Charsets.UTF_8))
        require(root.optInt("schemaVersion", 1) == 1) { "This backup version is not supported." }

        val customers = mutableListOf<Customer>()
        val ca = root.optJSONArray("customers") ?: JSONArray()
        for (i in 0 until ca.length()) {
            val o = ca.getJSONObject(i)
            customers.add(Customer(o.optLong("id"),o.optString("name"),o.optString("fatherName"),
                o.optString("phone"),o.optString("whatsapp"),o.optString("address"),o.optString("city"),
                o.optString("notes"),o.optLong("createdAt",System.currentTimeMillis())))
        }
        val measurements = mutableListOf<Measurement>()
        val ma = root.optJSONArray("measurements") ?: JSONArray()
        for (i in 0 until ma.length()) {
            val o=ma.getJSONObject(i)
            measurements.add(Measurement(o.optLong("id"),o.optLong("customerId"),o.optString("gender"),
                o.optString("garment"),o.optString("chest"),o.optString("waist"),o.optString("hip"),
                o.optString("shoulder"),o.optString("sleeve"),o.optString("shirtLength"),
                o.optString("neck"),o.optString("inseam"),o.optString("trouserLength"),
                o.optString("armhole"),o.optString("notes"),o.optLong("measuredAt",System.currentTimeMillis())))
        }
        val orders = mutableListOf<TailorOrder>()
        val oa=root.optJSONArray("orders") ?: JSONArray()
        for(i in 0 until oa.length()) {
            val o=oa.getJSONObject(i)
            orders.add(TailorOrder(o.optLong("id"),o.optLong("customerId"),o.optString("garment"),
                o.optString("fabric"),o.optInt("quantity",1),o.optDouble("total"),o.optDouble("advance"),
                o.optLong("deliveryAt"),o.optString("status","New"),o.optString("notes"),o.optLong("createdAt")))
        }
        val payments=mutableListOf<Payment>()
        val pa=root.optJSONArray("payments") ?: JSONArray()
        for(i in 0 until pa.length()) {
            val o=pa.getJSONObject(i)
            payments.add(Payment(o.optLong("id"),o.optLong("orderId"),o.optDouble("amount"),
                o.optString("method","Cash"),o.optString("note"),o.optLong("paidAt")))
        }
        val expenses=mutableListOf<Expense>()
        val ea=root.optJSONArray("expenses") ?: JSONArray()
        for(i in 0 until ea.length()) {
            val o=ea.getJSONObject(i)
            expenses.add(Expense(o.optLong("id"),o.optString("title"),o.optDouble("amount"),
                o.optString("category","General"),o.optLong("spentAt")))
        }
        val stock=mutableListOf<StockItem>()
        val ia=root.optJSONArray("inventory") ?: JSONArray()
        for(i in 0 until ia.length()) {
            val o=ia.getJSONObject(i)
            stock.add(StockItem(o.optLong("id"),o.optString("name"),o.optDouble("quantity"),
                o.optString("unit","m"),o.optDouble("cost"),o.optString("notes")))
        }

        // Validate all parent references before replacing local records.
        val customerIds=customers.map { it.id }.toSet()
        require(measurements.all { it.customerId in customerIds }) { "Backup contains measurements with missing customers." }
        require(orders.all { it.customerId in customerIds }) { "Backup contains orders with missing customers." }
        val orderIds=orders.map { it.id }.toSet()
        require(payments.all { it.orderId in orderIds }) { "Backup contains payments with missing orders." }

        db.withTransaction {
            val dao=db.dao()
            dao.clearPayments()
            dao.clearOrders()
            dao.clearMeasurements()
            dao.clearCustomers()
            dao.clearExpenses()
            dao.clearStock()
            if(customers.isNotEmpty()) dao.insertCustomers(customers)
            if(measurements.isNotEmpty()) dao.insertMeasurements(measurements)
            if(orders.isNotEmpty()) dao.insertOrders(orders)
            if(payments.isNotEmpty()) dao.insertPayments(payments)
            if(expenses.isNotEmpty()) dao.insertExpenses(expenses)
            if(stock.isNotEmpty()) dao.insertStock(stock)
        }
    }
}
