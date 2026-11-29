package pk.smarttailor.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Entity(tableName = "customers", indices = [Index("phone")])
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val fatherName: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val address: String = "",
    val city: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<Customer>>
    @Query("SELECT * FROM customers WHERE name LIKE '%' || :query || '%' OR phone LIKE '%' || :query || '%' ORDER BY createdAt DESC")
    fun search(query: String): Flow<List<Customer>>
    @Insert suspend fun insert(customer: Customer): Long
    @Update suspend fun update(customer: Customer)
    @Delete suspend fun delete(customer: Customer)
    @Query("SELECT COUNT(*) FROM customers") fun count(): Flow<Int>
}

@Database(entities = [Customer::class], version = 1, exportSchema = true)
abstract class SmartTailorDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
}

class MainActivity : ComponentActivity() {
    private lateinit var database: SmartTailorDatabase
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        database = Room.databaseBuilder(applicationContext, SmartTailorDatabase::class.java, "smart-tailor.db").build()
        setContent { SmartTailorApp(database, onSave = { customer -> lifecycleScope.launch { database.customerDao().insert(customer) } }, onDelete = { customer -> lifecycleScope.launch { database.customerDao().delete(customer) } }) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartTailorApp(db: SmartTailorDatabase, onSave: (Customer) -> Unit, onDelete: (Customer) -> Unit) {
    var urdu by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val customers by (if (query.isBlank()) db.customerDao().observeAll() else db.customerDao().search(query)).collectAsState(initial = emptyList())
    val navy = androidx.compose.ui.graphics.Color(0xFF14243A)
    MaterialTheme(colorScheme = lightColorScheme(primary = navy, secondary = androidx.compose.ui.graphics.Color(0xFFC5A45D))) {
        Scaffold(
            topBar = { TopAppBar(title = { Text("SMART TAILOR") }, actions = { TextButton(onClick = { urdu = !urdu }) { Text(if (urdu) "English" else "اردو") } }) },
            bottomBar = { NavigationBar {
                val labels = if (urdu) listOf("ہوم", "گاہک", "آرڈرز", "مزید") else listOf("Home", "Customers", "Orders", "More")
                val icons = listOf(Icons.Default.Home, Icons.Default.People, Icons.Default.Receipt, Icons.Default.Settings)
                labels.forEachIndexed { i, label -> NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(icons[i], null) }, label = { Text(label) }) }
            } },
            floatingActionButton = { if (tab == 1) FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, "Add customer") } }
        ) { padding ->
            when (tab) {
                0 -> Dashboard(Modifier.padding(padding), customers.size, urdu)
                1 -> Column(Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
                    Text(if (urdu) "گاہک" else "Customers", style = MaterialTheme.typography.headlineSmall)
                    OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), label = { Text(if (urdu) "تلاش کریں" else "Search name or phone") }, leadingIcon = { Icon(Icons.Default.Search, null) })
                    Spacer(Modifier.height(8.dp))
                    LazyColumn { items(customers, key = { it.id }) { c ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            ListItem(headlineContent = { Text(c.name) }, supportingContent = { Text("ID: ST-%05d  •  %s".format(c.id, c.phone)) }, trailingContent = { IconButton(onClick = { onDelete(c) }) { Icon(Icons.Default.Delete, "Delete") } })
                        }
                    } }
                }
                2 -> SimplePage(if (urdu) "آرڈرز" else "Orders", if (urdu) "آرڈر مینجمنٹ اگلی اپ ڈیٹ میں شامل ہوگی۔" else "Order management is scheduled for the next development phase.", Modifier.padding(padding))
                else -> SimplePage(if (urdu) "ترتیبات" else "Settings", if (urdu) "زبان تبدیل کرنے کے لیے اوپر بٹن استعمال کریں۔" else "Use the language button above to switch the interface language.", Modifier.padding(padding))
            }
            if (showAdd) AddCustomerDialog(urdu, onDismiss = { showAdd = false }, onSave = { onSave(it); showAdd = false })
        }
    }
}

@Composable
fun Dashboard(modifier: Modifier, count: Int, urdu: Boolean) {
    Column(modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(if (urdu) "کاروباری ڈیش بورڈ" else "Business Dashboard", style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(20.dp)) {
            Text(if (urdu) "کل گاہک" else "Total Customers", style = MaterialTheme.typography.titleMedium)
            Text(count.toString(), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        } }
        Text(if (urdu) "SMART TAILOR میں خوش آمدید" else "Welcome to SMART TAILOR", style = MaterialTheme.typography.titleLarge)
        Text(if (urdu) "اپنے گاہکوں کا ریکارڈ آف لائن محفوظ کریں۔" else "Your customer records are stored locally on this device.")
    }
}

@Composable
fun SimplePage(title: String, message: String, modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp)) { Text(title, style = MaterialTheme.typography.headlineSmall); Spacer(Modifier.height(12.dp)); Text(message) }
}

@Composable
fun AddCustomerDialog(urdu: Boolean, onDismiss: () -> Unit, onSave: (Customer) -> Unit) {
    var name by remember { mutableStateOf("") }
    var father by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var whatsapp by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (urdu) "نیا گاہک" else "Add customer") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text(if (urdu) "پورا نام" else "Full name") }, singleLine = true)
            OutlinedTextField(father, { father = it }, label = { Text(if (urdu) "والد کا نام" else "Father name") }, singleLine = true)
            OutlinedTextField(phone, { phone = it }, label = { Text(if (urdu) "موبائل نمبر" else "Mobile number") }, singleLine = true)
            OutlinedTextField(whatsapp, { whatsapp = it }, label = { Text("WhatsApp") }, singleLine = true)
            OutlinedTextField(address, { address = it }, label = { Text(if (urdu) "پتہ" else "Address") })
        } },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(Customer(name = name.trim(), fatherName = father.trim(), phone = phone.trim(), whatsapp = whatsapp.trim(), address = address.trim())) }) { Text(if (urdu) "محفوظ کریں" else "Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (urdu) "منسوخ" else "Cancel") } })
}
