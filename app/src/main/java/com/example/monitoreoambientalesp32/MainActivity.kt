package com.example.monitoreoambientalesp32

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class LecturaAmbiental(
    val temperatura: Double?,
    val humedad: Double?,
    val co2Estimado: Double?,
    val estado: String,
    val mqValido: Boolean
)

private val AzulOscuro = Color(0xFF123C66)
private val AzulSuave = Color(0xFF527899)
private val Verde = Color(0xFF31BD70)
private val Amarillo = Color(0xFFFFC44D)
private val Rojo = Color(0xFFF26B70)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { AppConInicio() } }
    }
}

@Composable
private fun AppConInicio() {
    var mostrarInicio by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(3000L)
        mostrarInicio = false
    }
    Crossfade(
        targetState = mostrarInicio,
        animationSpec = tween(durationMillis = 400),
        label = "TransicionInicio"
    ) { inicio ->
        if (inicio) PantallaInicio() else PantallaMonitoreo()
    }
}

@Composable
private fun PantallaInicio() {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(Color.White)
    ) {
        Image(
            painter = painterResource(R.drawable.pantalla_inicio),
            contentDescription = "Bienvenida a Monitoreo Ambiental",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )
        // Cubre el círculo impreso en la imagen y dibuja uno animado real.
        Box(
            modifier = Modifier.align(Alignment.TopCenter)
                .offset(y = maxHeight * 0.765f)
                .size(94.dp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(46.dp),
                color = Color(0xFF2196F3),
                strokeWidth = 4.dp
            )
        }
    }
}

@Composable
private fun PantallaMonitoreo() {
    var lectura by remember { mutableStateOf<LecturaAmbiental?>(null) }
    var mensaje by remember { mutableStateOf("Conectando con Firebase...") }
    var conectado by remember { mutableStateOf<Boolean?>(null) }
    var errorFirebase by remember { mutableStateOf<String?>(null) }
    // No confundimos datos guardados en Firebase con lecturas nuevas.
    var ultimoSegundoESP32 by remember { mutableStateOf<Long?>(null) }
    var ultimoCambioReal by remember { mutableStateOf<Long?>(null) }
    var relojActual by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    // Reloj de pantalla: 50 ms permite que la barra se llene suavemente.
    LaunchedEffect(Unit) {
        while (true) {
            delay(50L)
            relojActual = SystemClock.elapsedRealtime()
        }
    }
    var ultimaActualizacion by remember { mutableStateOf("--:--:--") }
    // Solo una de las tres tarjetas puede estar ampliada a la vez.
    var tarjetaExpandida by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val referencia = FirebaseDatabase.getInstance(
            "https://monitoreoambientalesp32-1f695-default-rtdb.firebaseio.com/"
        ).getReference("monitoreo/actual")
        val conexionRef = FirebaseDatabase.getInstance(
            "https://monitoreoambientalesp32-1f695-default-rtdb.firebaseio.com/"
        ).getReference(".info/connected")
        val conexionListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                conectado = snapshot.getValue(Boolean::class.java) == true
            }
            override fun onCancelled(error: DatabaseError) {
                conectado = false
                errorFirebase = error.message
            }
        }
        conexionRef.addValueEventListener(conexionListener)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                errorFirebase = null
                if (!snapshot.exists()) {
                    lectura = null
                    mensaje = "Aún no hay datos en Firebase"
                    return
                }
                // segundosEncendido crece en la placa; un cambio confirma
                // una publicación nueva, no solo datos almacenados o cacheados.
                val segundosESP32 = (snapshot.child("segundosEncendido").value as? Number)?.toLong()
                if (segundosESP32 != null) {
                    if (ultimoSegundoESP32 != null && segundosESP32 != ultimoSegundoESP32) {
                        ultimoCambioReal = SystemClock.elapsedRealtime()
                        ultimaActualizacion = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                    }
                    ultimoSegundoESP32 = segundosESP32
                }
                lectura = LecturaAmbiental(
                    temperatura = (snapshot.child("temperatura").value as? Number)?.toDouble(),
                    humedad = (snapshot.child("humedad").value as? Number)?.toDouble(),
                    co2Estimado = (snapshot.child("co2Estimado").value as? Number)?.toDouble(),
                    estado = snapshot.child("estado").getValue(String::class.java) ?: "SIN DATOS",
                    mqValido = snapshot.child("mqValido").getValue(Boolean::class.java) ?: false
                )
                mensaje = "Datos recibidos"
            }
            override fun onCancelled(error: DatabaseError) {
                errorFirebase = error.message
                mensaje = "Error de Firebase: ${error.message}"
            }
        }
        referencia.addValueEventListener(listener)
        onDispose {
            referencia.removeEventListener(listener)
            conexionRef.removeEventListener(conexionListener)
        }
    }

    val edadLectura = ultimoCambioReal?.let { (relojActual - it).coerceAtLeast(0L) }
    val recibiendoEnVivo = conectado == true && errorFirebase == null &&
            edadLectura != null && edadLectura <= 30_000L
    val estadoConexion = when {
        errorFirebase != null -> "Error de Firebase"
        conectado == false -> "Sin conexión a Firebase"
        conectado == null -> "Comprobando conexión"
        recibiendoEnVivo -> "Recibiendo datos"
        else -> "Esperando datos de la ESP32"
    }
    val colorConexion = when {
        errorFirebase != null || conectado == false -> Rojo
        recibiendoEnVivo -> Color(0xFF187C51)
        else -> Color(0xFFB16A16)
    }

    val estado = lectura?.estado ?: "SIN DATOS"
    val colorEstado = when (estado) {
        "VERDE" -> Verde
        "AMARILLO" -> Amarillo
        "ROJO" -> Rojo
        else -> Color(0xFFB8C3CD)
    }
    val descripcion = when (estado) {
        "VERDE" -> "Estado verde"
        "AMARILLO" -> "Atención: estado amarillo"
        "ROJO" -> "Alerta: estado rojo"
        else -> "Esperando lecturas"
    }

    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                listOf(Color(0xFF8CC5F4), Color(0xFFD9EEFF), Color(0xFFF5F9FF))
            )
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Monitoreo Ambiental", color = AzulOscuro,
                fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("Calidad del aire en tiempo real", color = AzulSuave, fontSize = 14.sp)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) {
                    TarjetaVidrio(
                        titulo = "TEMPERATURA",
                        valor = formato(lectura?.temperatura, "°C", 1),
                        emoji = "🌡️",
                        expandible = true,
                        expandida = tarjetaExpandida == "temperatura",
                        detalle = "Temperatura ambiental medida por el sensor DHT22.",
                        alPulsar = { tarjetaExpandida = if (tarjetaExpandida == "temperatura") null else "temperatura" }
                    )
                }
                Box(Modifier.weight(1f)) {
                    TarjetaVidrio(
                        titulo = "HUMEDAD",
                        valor = formato(lectura?.humedad, "%", 1),
                        emoji = "💧",
                        expandible = true,
                        expandida = tarjetaExpandida == "humedad",
                        detalle = "Humedad relativa medida por el sensor DHT22.",
                        alPulsar = { tarjetaExpandida = if (tarjetaExpandida == "humedad") null else "humedad" }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) {
                    TarjetaVidrio(
                        titulo = "CO₂ ESTIMADO",
                        valor = if (lectura?.mqValido == true) formato(lectura?.co2Estimado, "ppm", 2)
                        else "Sin lectura",
                        emoji = "☁️",
                        expandible = true,
                        expandida = tarjetaExpandida == "co2",
                        detalle = "Estimación experimental del sensor MQ-135; no es una medición certificada de CO₂.",
                        alPulsar = { tarjetaExpandida = if (tarjetaExpandida == "co2") null else "co2" }
                    )
                }
                Box(Modifier.weight(1f)) {
                    TarjetaVidrio("ESTADO DEL AIRE", estado, "🍃", colorEstado)
                }
            }

            PanelVidrio {
                Text("Semáforo ambiental", color = AzulOscuro,
                    fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LuzSemaforo(Verde, estado == "VERDE")
                    LuzSemaforo(Amarillo, estado == "AMARILLO")
                    LuzSemaforo(Rojo, estado == "ROJO")
                }
                Spacer(Modifier.height(12.dp))
                Text(descripcion, modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center, color = AzulOscuro,
                    fontWeight = FontWeight.Medium)
            }

            PanelVidrio {
                Text("Actividad de datos", color = AzulOscuro,
                    fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(colorConexion))
                    Spacer(Modifier.width(9.dp))
                    Text(
                        estadoConexion + if (recibiendoEnVivo || conectado == null ||
                            (conectado == true && !recibiendoEnVivo && errorFirebase == null))
                            ".".repeat(((relojActual / 1000L) % 4).toInt()) else "",
                        color = colorConexion, fontWeight = FontWeight.SemiBold, fontSize = 14.sp
                    )
                }
                Spacer(Modifier.height(12.dp))
                // El contador de la ESP32 marca el inicio de cada ciclo.
                // Si la publicación tarda más de 3 s, la barra queda al 100 %
                // hasta que llegue la siguiente (no inventamos datos).
                val avance = if (recibiendoEnVivo && edadLectura != null) {
                    (edadLectura.toFloat() / 3_000f).coerceIn(0f, 1f)
                } else 0f
                BarraLecturas(avance, recibiendoEnVivo, colorConexion)
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        recibiendoEnVivo -> "Ciclo estimado: ${(avance * 3).toInt()} de 3 s"
                        conectado == false || errorFirebase != null -> "Progreso detenido: sin conexión"
                        else -> "Progreso detenido: esperando nueva lectura"
                    },
                    color = AzulSuave, fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                Text("Última lectura nueva: $ultimaActualizacion",
                    color = AzulOscuro, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        errorFirebase != null -> "Error: ${errorFirebase}"
                        conectado == false -> "Revisa el Internet del teléfono y la conexión a Firebase."
                        recibiendoEnVivo -> "Se detectan nuevas publicaciones de la ESP32."
                        else -> "Esperando que aumente el contador de la ESP32."
                    },
                    color = AzulSuave, fontSize = 11.sp
                )
            }
            Text("CO₂ estimado: valor experimental del sensor MQ-135.",
                color = AzulSuave, fontSize = 12.sp)
        }
    }
}

// Barra de 0 a 100 % durante 3 segundos medidos desde una publicación real.
// No es una transferencia de datos: es el tiempo transcurrido del ciclo esperado.
@Composable
private fun BarraLecturas(progreso: Float, activa: Boolean, color: Color) {
    Box(
        modifier = Modifier.fillMaxWidth().height(10.dp)
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.18f))
    ) {
        if (activa) {
            Box(
                modifier = Modifier.fillMaxWidth(progreso).fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF59D7BE), color)
                        )
                    )
            )
        }
    }
}

@Composable
private fun TarjetaVidrio(
    titulo: String,
    valor: String,
    emoji: String,
    colorValor: Color = AzulOscuro,
    expandible: Boolean = false,
    expandida: Boolean = false,
    detalle: String = "",
    alPulsar: () -> Unit = {}
) {
    val altura by animateDpAsState(
        targetValue = if (expandida) 244.dp else 154.dp,
        animationSpec = tween(durationMillis = 300),
        label = "AlturaTarjeta"
    )
    val tarjeta = if (expandible) Modifier.clickable(onClick = alPulsar) else Modifier

    Column(
        modifier = Modifier.fillMaxWidth().height(altura)
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = if (expandida) 0.78f else 0.58f))
            .border(1.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(22.dp))
            .then(tarjeta)
            .padding(14.dp)
            .animateContentSize(animationSpec = tween(300)),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(emoji, fontSize = if (expandida) 30.sp else 24.sp)
            if (expandible) Text(if (expandida) "−" else "+",
                fontSize = 22.sp, color = AzulSuave)
        }
        Text(titulo, color = AzulSuave, fontSize = 11.sp,
            fontWeight = FontWeight.Medium)
        Text(valor, color = colorValor, fontWeight = FontWeight.Bold,
            fontSize = if (expandida) {
                if (valor.length > 12) 21.sp else 29.sp
            } else if (valor.length > 10) 17.sp else 22.sp,
            maxLines = 2)
        AnimatedVisibility(visible = expandida && expandible) {
            Text(detalle, color = AzulSuave, fontSize = 12.sp,
                lineHeight = 15.sp, maxLines = 4)
        }
    }
}

@Composable
private fun PanelVidrio(contenido: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.60f))
            .border(1.dp, Color.White.copy(alpha = 0.95f), RoundedCornerShape(22.dp))
            .padding(18.dp),
        content = contenido
    )
}

@Composable
private fun LuzSemaforo(color: Color, activa: Boolean) {
    Box(
        modifier = Modifier.size(if (activa) 60.dp else 47.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = if (activa) 1f else 0.28f))
            .border(if (activa) 4.dp else 2.dp,
                Color.White.copy(alpha = 0.75f), CircleShape)
    )
}

private fun formato(valor: Double?, unidad: String, decimales: Int): String {
    if (valor == null) return "--"
    return String.format(Locale.getDefault(), "%.${decimales}f %s", valor, unidad)
}
