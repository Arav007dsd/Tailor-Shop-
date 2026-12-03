package pk.smarttailor.app

import android.app.Activity
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Entity(tableName = "customers")
data class Customer(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val fatherName: String = "", val phone: String = "", val whatsapp: String = "", val address: String = "", val city: String = "", val notes: String = "", val createdAt: Long = System.currentTimeMillis())

@Entity(tableName = "measurements", indices = [Index("customerId")])
data class Measurement(@PrimaryKey(autoGenerate = true) val id: Long = 0, val customerId: Long, val gender: String, val garment: String, val chest: String = "", val waist: String = "", val hip: String = "", val shoulder: String = "", val sleeve: String = "", val shirtLength: String = "", val neck: String = "", val inseam: String = "", val trouserLength: String = "", val armhole: String = "", val notes: String = "", val measuredAt: Long = System.currentTimeMillis())

@Entity(tableName = "orders", indices = [Index("customerId")])
data class TailorOrder(@PrimaryKey(autoGenerate = true) val id: Long = 0, val customerId: Long, val garment: String, val fabric: String = "", val quantity: Int = 1, val total: Double, val advance: Double = 0.0, val deliveryAt: Long, val status: String = "New", val notes: String = "", val createdAt: Long = System.currentTimeMillis())

@Entity(tableName = "payments", indices = [Index("orderId")])
data class Payment(@PrimaryKey(autoGenerate = true) val id: Long = 0, val orderId: Long, val amount: Double, val method: String = "Cash", val note: String = "", val paidAt: Long = System.currentTimeMillis())

@Entity(tableName = "expenses")
data class Expense(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val amount: Double, val category: String = "General", val spentAt: Long = System.currentTimeMillis())

@Entity(tableName = "inventory")
data class StockItem(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val quantity: Double, val unit: String = "m", val cost: Double = 0.0, val notes: String = "")

@Dao
interface TailorDao {
 @Query("SELECT * FROM customers ORDER BY createdAt DESC") fun customers(): Flow<List<Customer>>
 @Query("SELECT * FROM customers WHERE name LIKE '%' || :q || '%' OR phone LIKE '%' || :q || '%' ORDER BY createdAt DESC") fun searchCustomers(q:String): Flow<List<Customer>>
 @Insert suspend fun addCustomer(x:Customer):Long
 @Update suspend fun updateCustomer(x:Customer)
 @Delete suspend fun deleteCustomer(x:Customer)
 @Query("DELETE FROM payments WHERE orderId IN (SELECT id FROM orders WHERE customerId=:customerId)") suspend fun deleteCustomerPayments(customerId:Long)
 @Query("DELETE FROM orders WHERE customerId=:customerId") suspend fun deleteCustomerOrders(customerId:Long)
 @Query("DELETE FROM measurements WHERE customerId=:customerId") suspend fun deleteCustomerMeasurements(customerId:Long)
 @Query("SELECT COUNT(*) FROM customers") fun customerCount():Flow<Int>
 @Query("SELECT * FROM measurements ORDER BY measuredAt DESC") fun measurements():Flow<List<Measurement>>
 @Query("SELECT * FROM measurements WHERE customerId=:id ORDER BY measuredAt DESC") fun measurementsFor(id:Long):Flow<List<Measurement>>
 @Insert suspend fun addMeasurement(x:Measurement)
 @Query("SELECT * FROM orders ORDER BY createdAt DESC") fun orders():Flow<List<TailorOrder>>
 @Insert suspend fun addOrder(x:TailorOrder):Long
 @Query("UPDATE orders SET status=:status WHERE id=:id") suspend fun setStatus(id:Long,status:String)
 @Query("SELECT * FROM payments ORDER BY paidAt DESC") fun payments():Flow<List<Payment>>
 @Insert suspend fun addPayment(x:Payment)
 @Insert suspend fun addExpense(x:Expense)
 @Query("SELECT * FROM expenses ORDER BY spentAt DESC") fun expenses():Flow<List<Expense>>
 @Insert suspend fun addStock(x:StockItem)
 @Query("SELECT * FROM inventory ORDER BY name") fun stock():Flow<List<StockItem>>
 @Query("SELECT * FROM customers") suspend fun allCustomers():List<Customer>
 @Query("SELECT * FROM measurements") suspend fun allMeasurements():List<Measurement>
 @Query("SELECT * FROM orders") suspend fun allOrders():List<TailorOrder>
 @Query("SELECT * FROM payments") suspend fun allPayments():List<Payment>
 @Query("SELECT * FROM expenses") suspend fun allExpenses():List<Expense>
 @Query("SELECT * FROM inventory") suspend fun allStock():List<StockItem>
 @Query("DELETE FROM payments") suspend fun clearPayments()
 @Query("DELETE FROM orders") suspend fun clearOrders()
 @Query("DELETE FROM measurements") suspend fun clearMeasurements()
 @Query("DELETE FROM customers") suspend fun clearCustomers()
 @Query("DELETE FROM expenses") suspend fun clearExpenses()
 @Query("DELETE FROM inventory") suspend fun clearStock()
 @Insert suspend fun insertCustomers(x:List<Customer>)
 @Insert suspend fun insertMeasurements(x:List<Measurement>)
 @Insert suspend fun insertOrders(x:List<TailorOrder>)
 @Insert suspend fun insertPayments(x:List<Payment>)
 @Insert suspend fun insertExpenses(x:List<Expense>)
 @Insert suspend fun insertStock(x:List<StockItem>)
}

@Database(entities=[Customer::class,Measurement::class,TailorOrder::class,Payment::class,Expense::class,StockItem::class],version=1,exportSchema=false)
abstract class SmartTailorDatabase:RoomDatabase(){ abstract fun dao():TailorDao }

class MainActivity:ComponentActivity(){
 private lateinit var db:SmartTailorDatabase
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
  db=Room.databaseBuilder(applicationContext,SmartTailorDatabase::class.java,"smart-tailor.db").build()
  setContent{TailorApp(db)}
 }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TailorApp(db:SmartTailorDatabase){
 val ctx= LocalContext.current; val scope= rememberCoroutineScope(); val dao=db.dao()
 var firebaseUser by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser) }
 var cloudBusy by remember { mutableStateOf(false) }
 var cloudMessage by remember { mutableStateOf("") }
 suspend fun syncCloudAfterChange() {
  val account=FirebaseAuth.getInstance().currentUser ?: return
  try {
   FirebaseCloudBackup.upload(db,account.uid)
   cloudMessage="Saved locally and backed up to Google Cloud."
  } catch(e:Exception) {
   cloudMessage="Saved on this phone. Cloud backup needs attention: ${e.localizedMessage ?: "Check internet and Firebase Storage setup."}"
  }
 }
 suspend fun signInWithGoogle() {
  cloudMessage = "Connecting to Google..."
  try {
   val webClientId = ctx.getString(R.string.default_web_client_id)
   val googleOption = GetGoogleIdOption.Builder()
    .setFilterByAuthorizedAccounts(false)
    .setServerClientId(webClientId)
    .setAutoSelectEnabled(false)
    .build()
   val credentialManager = CredentialManager.create(ctx)
   val request = GetCredentialRequest.Builder()
    .addCredentialOption(googleOption)
    .build()
   // If there is no previously available Google credential, launch the explicit
   // Sign in with Google flow so the user can choose an account.
   val result = try {
    credentialManager.getCredential(ctx, request)
   } catch (e: GetCredentialException) {
    if (e.type != GetCredentialException.TYPE_NO_CREDENTIAL) throw e
    val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
    val signInRequest = GetCredentialRequest.Builder()
     .addCredentialOption(signInOption)
     .build()
    credentialManager.getCredential(ctx, signInRequest)
   }
   val credential = result.credential
   if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
    val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
    val firebaseCredential = GoogleAuthProvider.getCredential(googleCredential.idToken, null)
    FirebaseAuth.getInstance().signInWithCredential(firebaseCredential).await()
    firebaseUser = FirebaseAuth.getInstance().currentUser
    cloudMessage = "Google account connected: ${firebaseUser?.email ?: "Account"}"
   } else {
    cloudMessage = "Google returned an unsupported sign-in credential. Please try again."
   }
  } catch (e: GetCredentialException) {
   cloudMessage = "Google sign-in could not finish: ${e.type}. Check internet, Google Play services, and Firebase OAuth SHA-1 settings."
  } catch (e: Exception) {
   cloudMessage = "Google/Firebase sign-in failed: ${e.localizedMessage ?: e.javaClass.simpleName}. If error code 10 appears, the APK signing SHA-1 must be added in Firebase."
  }
 }
 var urdu by remember { mutableStateOf(false) }; var tab by remember { mutableIntStateOf(0) }
 var dialog by remember { mutableStateOf("") }; var search by remember { mutableStateOf("") }
 val customers by (if(search.isBlank()) dao.customers() else dao.searchCustomers(search)).collectAsState(initial=emptyList())
 val measurements by dao.measurements().collectAsState(initial=emptyList())
 val orders by dao.orders().collectAsState(initial=emptyList())
 val payments by dao.payments().collectAsState(initial=emptyList())
 val expenses by dao.expenses().collectAsState(initial=emptyList())
 val stock by dao.stock().collectAsState(initial=emptyList())
 val count by dao.customerCount().collectAsState(initial=0)
 val backupLauncher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri:Uri?-> if(uri!=null) scope.launch { try { val root=JSONObject(); root.put("customers",JSONArray(dao.allCustomers().map{JSONObject().put("id",it.id).put("name",it.name).put("fatherName",it.fatherName).put("phone",it.phone).put("whatsapp",it.whatsapp).put("address",it.address).put("city",it.city).put("notes",it.notes).put("createdAt",it.createdAt)})); root.put("measurements",JSONArray(dao.allMeasurements().map{JSONObject().put("id",it.id).put("customerId",it.customerId).put("gender",it.gender).put("garment",it.garment).put("chest",it.chest).put("waist",it.waist).put("hip",it.hip).put("shoulder",it.shoulder).put("sleeve",it.sleeve).put("shirtLength",it.shirtLength).put("neck",it.neck).put("inseam",it.inseam).put("trouserLength",it.trouserLength).put("armhole",it.armhole).put("notes",it.notes).put("measuredAt",it.measuredAt)})); root.put("orders",JSONArray(dao.allOrders().map{JSONObject().put("id",it.id).put("customerId",it.customerId).put("garment",it.garment).put("fabric",it.fabric).put("quantity",it.quantity).put("total",it.total).put("advance",it.advance).put("deliveryAt",it.deliveryAt).put("status",it.status).put("notes",it.notes).put("createdAt",it.createdAt)})); root.put("payments",JSONArray(dao.allPayments().map{JSONObject().put("id",it.id).put("orderId",it.orderId).put("amount",it.amount).put("method",it.method).put("note",it.note).put("paidAt",it.paidAt)})); root.put("expenses",JSONArray(dao.allExpenses().map{JSONObject().put("id",it.id).put("title",it.title).put("amount",it.amount).put("category",it.category).put("spentAt",it.spentAt)})); root.put("inventory",JSONArray(dao.allStock().map{JSONObject().put("id",it.id).put("name",it.name).put("quantity",it.quantity).put("unit",it.unit).put("cost",it.cost).put("notes",it.notes)})); ctx.contentResolver.openOutputStream(uri)?.use{it.write(root.toString(2).toByteArray())} }catch(e:Exception){} } }
 val restoreLauncher=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri:Uri?->if(uri!=null)scope.launch{try{val text=ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()?:return@launch;val root=JSONObject(text);dao.clearPayments();dao.clearOrders();dao.clearMeasurements();dao.clearCustomers();dao.clearExpenses();dao.clearStock()
  val ca=root.optJSONArray("customers")?:JSONArray();val cs=mutableListOf<Customer>();for(i in 0 until ca.length()){val o=ca.getJSONObject(i);cs.add(Customer(id=o.optLong("id"),name=o.optString("name"),fatherName=o.optString("fatherName"),phone=o.optString("phone"),whatsapp=o.optString("whatsapp"),address=o.optString("address"),city=o.optString("city"),notes=o.optString("notes"),createdAt=o.optLong("createdAt")))};if(cs.isNotEmpty())dao.insertCustomers(cs)
  val ma=root.optJSONArray("measurements")?:JSONArray();val ms=mutableListOf<Measurement>();for(i in 0 until ma.length()){val o=ma.getJSONObject(i);ms.add(Measurement(id=o.optLong("id"),customerId=o.optLong("customerId"),gender=o.optString("gender"),garment=o.optString("garment"),chest=o.optString("chest"),waist=o.optString("waist"),hip=o.optString("hip"),shoulder=o.optString("shoulder"),sleeve=o.optString("sleeve"),shirtLength=o.optString("shirtLength"),neck=o.optString("neck"),inseam=o.optString("inseam"),trouserLength=o.optString("trouserLength"),armhole=o.optString("armhole"),notes=o.optString("notes"),measuredAt=o.optLong("measuredAt")))};if(ms.isNotEmpty())dao.insertMeasurements(ms)
  val oa=root.optJSONArray("orders")?:JSONArray();val os=mutableListOf<TailorOrder>();for(i in 0 until oa.length()){val o=oa.getJSONObject(i);os.add(TailorOrder(id=o.optLong("id"),customerId=o.optLong("customerId"),garment=o.optString("garment"),fabric=o.optString("fabric"),quantity=o.optInt("quantity"),total=o.optDouble("total"),advance=o.optDouble("advance"),deliveryAt=o.optLong("deliveryAt"),status=o.optString("status"),notes=o.optString("notes"),createdAt=o.optLong("createdAt")))};if(os.isNotEmpty())dao.insertOrders(os)
  val pa=root.optJSONArray("payments")?:JSONArray();val ps=mutableListOf<Payment>();for(i in 0 until pa.length()){val o=pa.getJSONObject(i);ps.add(Payment(id=o.optLong("id"),orderId=o.optLong("orderId"),amount=o.optDouble("amount"),method=o.optString("method"),note=o.optString("note"),paidAt=o.optLong("paidAt")))};if(ps.isNotEmpty())dao.insertPayments(ps)
  val ea=root.optJSONArray("expenses")?:JSONArray();val es=mutableListOf<Expense>();for(i in 0 until ea.length()){val o=ea.getJSONObject(i);es.add(Expense(id=o.optLong("id"),title=o.optString("title"),amount=o.optDouble("amount"),category=o.optString("category"),spentAt=o.optLong("spentAt")))};if(es.isNotEmpty())dao.insertExpenses(es)
  val ia=root.optJSONArray("inventory")?:JSONArray();val ins=mutableListOf<StockItem>();for(i in 0 until ia.length()){val o=ia.getJSONObject(i);ins.add(StockItem(id=o.optLong("id"),name=o.optString("name"),quantity=o.optDouble("quantity"),unit=o.optString("unit"),cost=o.optDouble("cost"),notes=o.optString("notes")))};if(ins.isNotEmpty())dao.insertStock(ins)
 }catch(e:Exception){}}}
 val labels=if(urdu)listOf("ہوم","گاہک","ناپ","آرڈرز","مزید")else listOf("Home","Customers","Measures","Orders","More")
 CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides if(urdu) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr){
 MaterialTheme(colorScheme=darkColorScheme(primary=androidx.compose.ui.graphics.Color(0xFFFF8A00),onPrimary=androidx.compose.ui.graphics.Color(0xFF1B1208),secondary=androidx.compose.ui.graphics.Color(0xFFFFB74D),background=androidx.compose.ui.graphics.Color(0xFF101010),surface=androidx.compose.ui.graphics.Color(0xFF1B1B1B),onSurface=androidx.compose.ui.graphics.Color(0xFFF5F5F5),surfaceVariant=androidx.compose.ui.graphics.Color(0xFF29231D)){
 if (firebaseUser == null) {
  Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF101010)), contentAlignment=Alignment.Center) {
   Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.spacedBy(18.dp)) {
    Box(Modifier.size(96.dp).background(androidx.compose.ui.graphics.Color(0xFFFF8A00), shape=MaterialTheme.shapes.extraLarge), contentAlignment=Alignment.Center) {
     Text("B", color=androidx.compose.ui.graphics.Color(0xFF111111), style=MaterialTheme.typography.displayLarge, fontWeight=FontWeight.Black)
    }
    Text("BIG BOSS TAILORS", color=androidx.compose.ui.graphics.Color(0xFFFF8A00), style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.ExtraBold, textAlign=TextAlign.Center)
    Text(if(urdu) "ایپ استعمال کرنے سے پہلے اپنے گوگل اکاؤنٹ سے سائن اِن کریں" else "Sign in with your Google account to continue", color=MaterialTheme.colorScheme.onSurface, textAlign=TextAlign.Center, style=MaterialTheme.typography.bodyLarge)
    Button(onClick={scope.launch { signInWithGoogle() }}, modifier=Modifier.fillMaxWidth().height(54.dp), enabled=!cloudBusy) {
     Text(if(cloudBusy) { if(urdu) "براہِ کرم انتظار کریں..." else "Please wait..." } else { if(urdu) "گوگل کے ساتھ سائن اِن کریں" else "Continue with Google" })
    }
    TextButton(onClick={urdu=!urdu}) { Text(if(urdu) "English" else "اردو", color=MaterialTheme.colorScheme.primary) }
    if(cloudMessage.isNotBlank()) Text(cloudMessage, color=MaterialTheme.colorScheme.error, textAlign=TextAlign.Center, style=MaterialTheme.typography.bodySmall)
   }
  }
 } else {
 Scaffold(topBar={TopAppBar(title={Text("BIG BOSS TAILORS")},actions={TextButton(onClick={urdu=!urdu}){Text(if(urdu)"English" else "اردو")}})},bottomBar={NavigationBar{labels.forEachIndexed{i,l->NavigationBarItem(selected=tab==i,onClick={tab=i},icon={Icon(listOf(Icons.Default.Home,Icons.Default.People,Icons.Default.Straighten,Icons.Default.Receipt,Icons.Default.MoreHoriz)[i],null)},label={Text(l)})}}},floatingActionButton={if(tab in 1..4)FloatingActionButton(containerColor=MaterialTheme.colorScheme.primary,contentColor=MaterialTheme.colorScheme.onPrimary,onClick={dialog=when(tab){1->"customer";2->"measure";3->"order";else->"more"}}){Icon(Icons.Default.Add,null)}}){pad->
 when(tab){
 0->Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Text(if(urdu)"کاروباری ڈیش بورڈ" else "Business Dashboard",style=MaterialTheme.typography.headlineSmall);StatCard("Customers",count.toString());StatCard("Orders",orders.size.toString());StatCard("Outstanding",money(orders.sumOf{(it.total-it.advance).coerceAtLeast(0.0)}));StatCard("Expenses",money(expenses.sumOf{it.amount}));Text("Upcoming / active orders",style=MaterialTheme.typography.titleMedium);orders.filter{it.status!="Delivered"&&it.status!="Cancelled"}.take(6).forEach{Text("#${it.id}  ${it.garment} • ${it.status} • ${date(it.deliveryAt)}")}}
 1 -> Column(Modifier.padding(pad).fillMaxSize().padding(12.dp)) {
   OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), label = { Text(if (urdu) "نام یا فون تلاش کریں" else "Search customer") })
   LazyColumn {
    items(customers, key = { it.id }) { c ->
     Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
      ListItem(
       headlineContent = { Text(c.name) },
       supportingContent = { Text("ST-%05d • %s • %s".format(c.id, c.phone, c.city)) },
       trailingContent = {
        Row {
         IconButton(onClick = {
          if (c.whatsapp.isNotBlank()) {
           try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + c.whatsapp.filter { ch -> ch.isDigit() }))) } catch (_: Exception) {}
          } else { dialog = "customer" }
         }) { Icon(Icons.Default.Chat, null) }
         IconButton(onClick = { dialog = "editCustomer:${c.id}" }) { Icon(Icons.Default.Edit, null) }
         IconButton(onClick = { scope.launch { dao.deleteCustomerPayments(c.id); dao.deleteCustomerOrders(c.id); dao.deleteCustomerMeasurements(c.id); dao.deleteCustomer(c); syncCloudAfterChange() } }) { Icon(Icons.Default.Delete, null) }
        }
       }
      )
     }
    }
   }
  }
 2->Column(Modifier.padding(pad).fillMaxSize().padding(12.dp)){LazyColumn{items(measurements,key={it.id}){m->val c=customers.find{it.id==m.customerId};Card(Modifier.fillMaxWidth().padding(vertical=4.dp)){ListItem(headlineContent={Text("${c?.name?: "Customer"} • ${m.garment}")},supportingContent={Text(if(urdu)"سینہ ${m.chest} | کمر ${m.waist} | کندھا ${m.shoulder} • ${date(m.measuredAt)}" else "Chest ${m.chest} | Waist ${m.waist} | Shoulder ${m.shoulder} • ${date(m.measuredAt)}")})}}}}
 3->Column(Modifier.padding(pad).fillMaxSize().padding(12.dp)){LazyColumn{items(orders,key={it.id}){o->val c=customers.find{it.id==o.customerId};val paid=o.advance+payments.filter{it.orderId==o.id}.sumOf{it.amount};Card(Modifier.fillMaxWidth().padding(vertical=4.dp)){Column(Modifier.padding(10.dp)){Text("#${o.id} • ${c?.name?: "Customer"} • ${o.garment}",style=MaterialTheme.typography.titleMedium);Text("Qty ${o.quantity} | Total ${money(o.total)} | Paid ${money(paid)} | Due ${money((o.total-paid).coerceAtLeast(0.0))}");Text("Delivery: ${date(o.deliveryAt)} • ${o.status}");Row{TextButton(onClick={dialog="payment:${o.id}"}){Text("Add payment")};TextButton(onClick={dialog="status:${o.id}"}){Text("Update status")};TextButton(onClick={shareReceipt(ctx,o,c?.name?:"Customer",paid)}){Text("PDF slip")}}}}}}}
 4->Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text("Business tools",style=MaterialTheme.typography.headlineSmall)
  Button(onClick={dialog="expense"},Modifier.fillMaxWidth()){Text("Add expense")}
  Button(onClick={dialog="stock"},Modifier.fillMaxWidth()){Text("Add inventory item")}
  Text(if(urdu)"گوگل اکاؤنٹ" else "Google account",style=MaterialTheme.typography.titleMedium)
  Text(firebaseUser?.email ?: if(urdu)"سائن اِن نہیں ہے" else "Not signed in")
  if(firebaseUser==null) Button(onClick={scope.launch { signInWithGoogle() }},Modifier.fillMaxWidth()){Text(if(urdu)"گوگل کے ساتھ سائن اِن کریں" else "Continue with Google") }
  else {
   Button(onClick={FirebaseAuth.getInstance().signOut();firebaseUser=null;cloudMessage="Signed out."},Modifier.fillMaxWidth()){Text("Sign out")}
   Button(enabled=!cloudBusy,onClick={scope.launch { cloudBusy=true;cloudMessage="Uploading backup...";try{FirebaseCloudBackup.upload(db,firebaseUser!!.uid);cloudMessage="Cloud backup uploaded successfully."}catch(e:Exception){cloudMessage="Backup failed: ${e.localizedMessage ?: "Check Firebase Storage rules."}"}finally{cloudBusy=false} }},modifier=Modifier.fillMaxWidth()){Text(if(urdu)"گوگل کلاؤڈ پر بیک اَپ" else "Back up to Google Cloud")}
   Button(enabled=!cloudBusy,onClick={scope.launch { cloudBusy=true;cloudMessage="Restoring cloud backup...";try{FirebaseCloudBackup.restore(db,firebaseUser!!.uid);cloudMessage="Cloud backup restored successfully."}catch(e:Exception){cloudMessage="Restore failed: ${e.localizedMessage ?: "No backup found or rules not deployed."}"}finally{cloudBusy=false} }},modifier=Modifier.fillMaxWidth()){Text(if(urdu)"گوگل کلاؤڈ سے بحال کریں" else "Restore from Google Cloud")}
  }
  if(cloudMessage.isNotBlank()) Text(cloudMessage,style=MaterialTheme.typography.bodySmall)
  Button(onClick={backupLauncher.launch("smart-tailor-backup.json")},Modifier.fillMaxWidth()){Text("Export local backup")}
  Button(onClick={restoreLauncher.launch(arrayOf("application/json"))},Modifier.fillMaxWidth()){Text("Restore local backup")}
  Text("Stock: ${stock.size} items • Payments: ${payments.size} • Expenses: ${expenses.size}")
  Text("Balance summary: ${money(orders.sumOf{it.total-it.advance-payments.filter{p->p.orderId==it.id}.sumOf{p->p.amount}})}")
 }
 }
}
 when{
 dialog=="customer"->CustomerForm(onClose={dialog=""},onSave={scope.launch{dao.addCustomer(it);syncCloudAfterChange()};dialog=""})
 dialog.startsWith("editCustomer:")->{
  val editId=dialog.substringAfter(":").toLongOrNull()
  val editing=customers.firstOrNull{it.id==editId}
  if(editing!=null) CustomerForm(existing=editing,onClose={dialog=""},onSave={scope.launch{dao.updateCustomer(it);syncCloudAfterChange()};dialog=""})
 }
 dialog=="measure"->MeasureForm(customers,urdu,onClose={dialog=""},onSave={scope.launch{dao.addMeasurement(it);syncCloudAfterChange()};dialog=""})
 dialog=="order"->OrderForm(customers,onClose={dialog=""},onSave={scope.launch{dao.addOrder(it);syncCloudAfterChange()};dialog=""})
 dialog=="expense"->ExpenseForm(onClose={dialog=""},onSave={scope.launch{dao.addExpense(it);syncCloudAfterChange()};dialog=""})
 dialog=="stock"->StockForm(onClose={dialog=""},onSave={scope.launch{dao.addStock(it);syncCloudAfterChange()};dialog=""})
 dialog.startsWith("payment:")->PaymentForm(dialog.substringAfter(":").toLongOrNull()?:0,onClose={dialog=""},onSave={scope.launch{dao.addPayment(it);syncCloudAfterChange()};dialog=""})
 dialog.startsWith("status:")->StatusForm(onClose={dialog=""},onSave={s->scope.launch{dao.setStatus(dialog.substringAfter(":").toLong(),s);syncCloudAfterChange()};dialog=""})
 }
 }
 }}
 }
@Composable fun StatCard(title:String,value:String){Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){Text(title);Text(value,style=MaterialTheme.typography.headlineMedium)}}}
fun money(v:Double)="PKR "+String.format(Locale.US,"%,.0f",v)
fun date(v:Long)=SimpleDateFormat("dd MMM yyyy",Locale.US).format(Date(v))
@Composable fun Field(label:String,value:String,onChange:(String)->Unit){OutlinedTextField(value,onChange,Modifier.fillMaxWidth(),label={Text(label)},singleLine=true)}
@Composable fun FormDialog(title:String,onClose:()->Unit,content:@Composable ColumnScope.()->Unit,save:()->Unit){AlertDialog(onDismissRequest=onClose,title={Text(title)},text={Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp),content=content)},confirmButton={TextButton(onClick=save){Text("Save")}},dismissButton={TextButton(onClick=onClose){Text("Cancel")}})}
@Composable fun CustomerForm(existing:Customer?=null,onClose:()->Unit,onSave:(Customer)->Unit){var n by remember(existing?.id){mutableStateOf(existing?.name?:"")};var f by remember(existing?.id){mutableStateOf(existing?.fatherName?:"")};var p by remember(existing?.id){mutableStateOf(existing?.phone?:"")};var w by remember(existing?.id){mutableStateOf(existing?.whatsapp?:"")};var a by remember(existing?.id){mutableStateOf(existing?.address?:"")};var city by remember(existing?.id){mutableStateOf(existing?.city?:"")};var notes by remember(existing?.id){mutableStateOf(existing?.notes?:"")};FormDialog(if(existing==null)"New customer" else "Edit customer",onClose,{Field("Full name *",n){n=it};Field("Father / husband name",f){f=it};Field("Phone",p){p=it};Field("WhatsApp number (country code)",w){w=it};Field("Address",a){a=it};Field("City",city){city=it};Field("Notes",notes){notes=it}},{if(n.isNotBlank())onSave(Customer(id=existing?.id?:0,name=n.trim(),fatherName=f,phone=p,whatsapp=w,address=a,city=city,notes=notes,createdAt=existing?.createdAt?:System.currentTimeMillis()))})}
@Composable fun MeasureForm(customers:List<Customer>,urdu:Boolean,onClose:()->Unit,onSave:(Measurement)->Unit){var cid by remember{mutableStateOf(customers.firstOrNull()?.id?.toString()?:"")};var gender by remember{mutableStateOf("Men")};var garment by remember{mutableStateOf("Shalwar Kameez")};var chest by remember{mutableStateOf("")};var waist by remember{mutableStateOf("")};var hip by remember{mutableStateOf("")};var shoulder by remember{mutableStateOf("")};var sleeve by remember{mutableStateOf("")};var length by remember{mutableStateOf("")};var neck by remember{mutableStateOf("")};var inseam by remember{mutableStateOf("")};var trouser by remember{mutableStateOf("")};var arm by remember{mutableStateOf("")};var notes by remember{mutableStateOf("")};FormDialog(if(urdu)"ناپ محفوظ کریں" else "Save measurements",onClose,{Text(if(urdu)"گاہک منتخب کریں" else "Select customer");Row{customers.forEach{c->TextButton(onClick={cid=c.id.toString()}){Text(c.name)}}};Text(if(urdu)"منتخب گاہک: $cid" else "Selected customer: $cid");Row{TextButton(onClick={gender="Men"}){Text(if(urdu)"مرد" else "Men")};TextButton(onClick={gender="Women"}){Text(if(urdu)"خواتین" else "Women")}};Field(if(urdu)"لباس کی قسم" else "Garment type",garment){garment=it};Field(if(urdu)"سینہ / چھاتی" else "Chest / Bust",chest){chest=it};Field(if(urdu)"کمر" else "Waist",waist){waist=it};Field(if(urdu)"کولہے" else "Hip",hip){hip=it};Field(if(urdu)"کندھا" else "Shoulder",shoulder){shoulder=it};Field(if(urdu)"آستین" else "Sleeve",sleeve){sleeve=it};Field(if(urdu)"قمیض کی لمبائی" else "Shirt / Kameez length",length){length=it};Field(if(urdu)"گلا" else "Neck",neck){neck=it};Field(if(urdu)"اندرونی ٹانگ کی پیمائش" else "Inseam",inseam){inseam=it};Field(if(urdu)"شلوار / پتلون کی لمبائی" else "Trouser length",trouser){trouser=it};Field(if(urdu)"بغل کا گھیر" else "Armhole",arm){arm=it};Field(if(urdu)"اضافی نوٹس" else "Notes",notes){notes=it}},{val id=cid.toLongOrNull();if(id!=null)onSave(Measurement(customerId=id,gender=gender,garment=garment,chest=chest,waist=waist,hip=hip,shoulder=shoulder,sleeve=sleeve,shirtLength=length,neck=neck,inseam=inseam,trouserLength=trouser,armhole=arm,notes=notes))})}
@Composable fun OrderForm(customers:List<Customer>,onClose:()->Unit,onSave:(TailorOrder)->Unit){var cid by remember{mutableStateOf(customers.firstOrNull()?.id?.toString()?:"")};var garment by remember{mutableStateOf("Shalwar Kameez")};var fabric by remember{mutableStateOf("")};var qty by remember{mutableStateOf("1")};var total by remember{mutableStateOf("")};var advance by remember{mutableStateOf("0")};var delivery by remember{mutableStateOf("7")};var notes by remember{mutableStateOf("")};FormDialog("New stitching order",onClose,{customers.forEach{c->TextButton(onClick={cid=c.id.toString()}){Text(c.name)}};Text("Customer ID: $cid");Field("Garment",garment){garment=it};Field("Fabric details",fabric){fabric=it};Field("Quantity",qty){qty=it};Field("Total price (PKR)",total){total=it};Field("Advance (PKR)",advance){advance=it};Field("Delivery in days",delivery){delivery=it};Field("Notes",notes){notes=it}},{val id=cid.toLongOrNull();val t=total.toDoubleOrNull();if(id!=null&&t!=null&&t>=0)onSave(TailorOrder(customerId=id,garment=garment,fabric=fabric,quantity=qty.toIntOrNull()?.coerceAtLeast(1)?:1,total=t,advance=advance.toDoubleOrNull()?:0.0,deliveryAt=System.currentTimeMillis()+(delivery.toLongOrNull()?:7)*86400000L,notes=notes))})}
@Composable fun PaymentForm(orderId:Long,onClose:()->Unit,onSave:(Payment)->Unit){var amount by remember{mutableStateOf("")};var method by remember{mutableStateOf("Cash")};var note by remember{mutableStateOf("")};FormDialog("Add payment • Order $orderId",onClose,{Field("Amount (PKR)",amount){amount=it};Field("Method (Cash / Bank / Easypaisa)",method){method=it};Field("Note",note){note=it}},{val a=amount.toDoubleOrNull();if(a!=null&&a>0)onSave(Payment(orderId=orderId,amount=a,method=method,note=note))})}
@Composable fun ExpenseForm(onClose:()->Unit,onSave:(Expense)->Unit){var title by remember{mutableStateOf("")};var amount by remember{mutableStateOf("")};var cat by remember{mutableStateOf("General")};FormDialog("Add expense",onClose,{Field("Expense title",title){title=it};Field("Amount PKR",amount){amount=it};Field("Category",cat){cat=it}},{val a=amount.toDoubleOrNull();if(title.isNotBlank()&&a!=null&&a>0)onSave(Expense(title=title,amount=a,category=cat))})}
@Composable fun StockForm(onClose:()->Unit,onSave:(StockItem)->Unit){var name by remember{mutableStateOf("")};var q by remember{mutableStateOf("")};var unit by remember{mutableStateOf("meter")};var cost by remember{mutableStateOf("0")};FormDialog("Add inventory",onClose,{Field("Item / fabric name",name){name=it};Field("Quantity",q){q=it};Field("Unit",unit){unit=it};Field("Cost PKR",cost){cost=it}},{val n=q.toDoubleOrNull();if(name.isNotBlank()&&n!=null)onSave(StockItem(name=name,quantity=n,unit=unit,cost=cost.toDoubleOrNull()?:0.0))})}
@Composable fun StatusForm(onClose:()->Unit,onSave:(String)->Unit){var s by remember{mutableStateOf("Cutting")};FormDialog("Update order status",onClose,{listOf("New","Cutting","Stitching","Ready","Delivered","Cancelled").forEach{TextButton(onClick={s=it}){Text(if(s==it)"✓ $it" else it)}}},{onSave(s)})}
fun shareReceipt(ctx:android.content.Context,order:TailorOrder,customer:String,paid:Double){try{val doc=PdfDocument();val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,1).create());val p=Paint().apply{textSize=18f};val lines=listOf("BIG BOSS TAILORS - ORDER RECEIPT","Order #${order.id}","Customer: $customer","Garment: ${order.garment}","Fabric: ${order.fabric}","Quantity: ${order.quantity}","Total: ${money(order.total)}","Paid: ${money(paid)}","Balance: ${money((order.total-paid).coerceAtLeast(0.0))}","Delivery: ${date(order.deliveryAt)}","Status: ${order.status}","Thank you for your order!");lines.forEachIndexed{i,s->page.canvas.drawText(s,40f,60f+i*42f,p)};doc.finishPage(page);val dir=File(ctx.cacheDir,"receipts").apply{mkdirs()};val file=File(dir,"order-${order.id}.pdf");file.outputStream().use{doc.writeTo(it)};doc.close();val uri=FileProvider.getUriForFile(ctx,ctx.packageName+".provider",file);ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)},"Share receipt"))}catch(_:Exception){}}
