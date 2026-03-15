package com.example.myapplication

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.MyApplicationTheme
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.NumberFormat
import java.util.*

// Clase de datos que refleja la estructura del CSV.
data class FinancialRecord(
    val fecha: String,
    val deudaFalabella: Long,
    val deudaBbva: Long,
    val deudaTuya: Long,
    val totalDeudas: Long,
    val ahorros: Long
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    FinancialAppScreen(context = this)
                }
            }
        }
    }
}

// Estados de la UI
enum class AppState { LOADING, SHOW_PICKER, SHOW_DATA, ERROR }

@Composable
fun FinancialAppScreen(context: Context) {
    var record by remember { mutableStateOf<FinancialRecord?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var appState by remember { mutableStateOf(AppState.LOADING) }

    val sharedPreferences = remember {
        context.getSharedPreferences("financial_app_prefs", Context.MODE_PRIVATE)
    }

    val processUri = { uri: Uri ->
        try {
            val latestRecord = readCsvAndGetLatestRecord(context, uri)
            if (latestRecord != null) {
                record = latestRecord
                appState = AppState.SHOW_DATA
            } else {
                errorMessage = "El archivo CSV está vacío o tiene un formato incorrecto."
                appState = AppState.ERROR
            }
        } catch (e: Exception) {
            errorMessage = "Error al procesar el archivo: ${e.message}"
            appState = AppState.ERROR
            sharedPreferences.edit().remove("file_uri").apply()
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri: Uri? ->
            if (uri != null) {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                sharedPreferences.edit().putString("file_uri", uri.toString()).apply()
                processUri(uri)
            } else if (appState == AppState.LOADING) {
                appState = AppState.SHOW_PICKER
            }
        }
    )

    LaunchedEffect(Unit) {
        val savedUriString = sharedPreferences.getString("file_uri", null)
        if (savedUriString == null) {
            appState = AppState.SHOW_PICKER
        } else {
            processUri(Uri.parse(savedUriString))
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Estado Financiero", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        when (appState) {
            AppState.LOADING -> CircularProgressIndicator()
            AppState.SHOW_DATA -> record?.let { FinancialDetailsView(record = it) }
            AppState.SHOW_PICKER, AppState.ERROR -> {
                PickerOrErrorView(appState, errorMessage) {
                    // ✅ LÍNEA CORREGIDA: Ahora aceptamos varios tipos de archivo.
                    filePickerLauncher.launch(arrayOf("text/csv", "text/plain", "*/*"))
                }
            }
        }
    }
}

@Composable
fun FinancialDetailsView(record: FinancialRecord) {
    val debtColor = Color(0xFFE57373) // Rojo suave
    val savingsColor = Color(0xFF81C784) // Verde suave
    val totalColor = Color(0xFF64B5F6) // Azul suave

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "Datos actualizados al ${record.fecha}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(24.dp))

        InfoRow(label = "Deuda Falabella", value = record.deudaFalabella, color = debtColor)
        InfoRow(label = "Deuda BBVA", value = record.deudaBbva, color = debtColor)
        InfoRow(label = "Deuda Tuya", value = record.deudaTuya, color = debtColor)
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

        InfoRow(label = "Total Deudas", value = record.totalDeudas, color = totalColor, isBold = true)
        InfoRow(label = "Ahorros", value = record.ahorros, color = savingsColor, isBold = true)
    }
}

@Composable
fun InfoRow(label: String, value: Long, color: Color, isBold: Boolean = false) {
    val format = NumberFormat.getCurrencyInstance(Locale("es", "CO")).apply {
        maximumFractionDigits = 0
    }
    val formattedAmount = format.format(value)

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(color.copy(alpha = 0.15f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = formattedAmount,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                color = color.copy(alpha = 1.0f)
            )
        }
    }
}

@Composable
fun PickerOrErrorView(appState: AppState, errorMessage: String?, onButtonClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val message = if (appState == AppState.ERROR) {
            errorMessage ?: "Ocurrió un error."
        } else {
            "Por favor, selecciona el archivo 'dinero.csv'."
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = if (appState == AppState.ERROR) MaterialTheme.colorScheme.error else LocalContentColor.current
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onButtonClick) { Text("Abrir archivo") }
    }
}

private fun readCsvAndGetLatestRecord(context: Context, uri: Uri): FinancialRecord? {
    val contentResolver = context.contentResolver
    val inputStream = contentResolver.openInputStream(uri)
        ?: throw Exception("No se pudo abrir el archivo.")

    val reader = BufferedReader(InputStreamReader(inputStream))
    val lines = reader.readLines().filter { it.isNotBlank() }
    reader.close()
    inputStream.close()

    if (lines.size < 2) {
        return null
    }

    val latestDataLine = lines[1]
    val values = latestDataLine.split(',').map { it.trim() }

    if (values.size < 6) {
        return null
    }

    return FinancialRecord(
        fecha = values[0],
        deudaFalabella = values[1].toLongOrNull() ?: 0,
        deudaBbva = values[2].toLongOrNull() ?: 0,
        deudaTuya = values[3].toLongOrNull() ?: 0,
        totalDeudas = values[4].toLongOrNull() ?: 0,
        ahorros = values[5].toLongOrNull() ?: 0
    )
}