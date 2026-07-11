package com.emilionavarro.mqtth

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hivemq.client.mqtt.MqttClient
import com.hivemq.client.mqtt.MqttGlobalPublishFilter
import com.hivemq.client.mqtt.mqtt5.Mqtt5AsyncClient
import kotlin.text.Charsets.UTF_8
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.emilionavarro.mqtth.ui.theme.MqttHTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            MqttHTheme  {
                MqttScreen()
            }
        }
    }
}


@Composable
fun MqttScreen() {

    var conexion by remember { mutableStateOf("Desconectado") }
    var publicacion by remember { mutableStateOf("") }
    var recibido by remember { mutableStateOf("") }

    var client by remember { mutableStateOf<Mqtt5AsyncClient?>(null) }

    val host = "03b8cc5ed2284c66a40783c817de6b43.s1.eu.hivemq.cloud"
    val port = 8883
    val username = "admin"
    val password = "12345678"

    // "LaunchedEffect" es ideal para inicializar conexiones, cargar datos o lanzar corutinas.
    // Una "corutina" es una forma de manejar código asíncrono y concurrente sin necesidad de bloquear el hilo principal
    // Es "Unit" porque se ejecutará una sola vez (no se reinicia en cada recomposición)
    LaunchedEffect(Unit) {

        //dispatcher para operaciones de entrada/salida (red, archivos, BD).
        //Aquí se usa porque la conexión MQTT es una operación de red y no debe bloquear el hilo principal (UI).
        withContext(Dispatchers.IO) {
            val mqttClient = MqttClient.builder()
                .useMqttVersion5()
                .serverHost(host)
                .serverPort(port)
                //conexión segura SSL por defecto
                .sslWithDefaultConfig()
                .buildAsync()



            mqttClient.connectWith()
                .simpleAuth()
                .username(username)
                .password(UTF_8.encode(password))
                .applySimpleAuth()
                .send()
                //callback que se ejecuta cuando la operación asíncrona termina, ya sea con éxito o con error.
                // "ack" es la confirmación de conexión (con códigos de razón, etc.). "ex" de error
                //dentro del bloque va la lógica para manejar éxito o fallo.
                .whenComplete { ack, ex ->
                    if (ex == null) {
                        conexion = "Conectado: ${ack.reasonCode}"
                        client = mqttClient

                        // Suscribirse
                        mqttClient.subscribeWith()
                            .topicFilter("valor-analogico")
                            .send()

                        // Listener de mensajes
                        //"MqttGlobalPublishFilter.ALL", recibir todos los mensajes publicados que lleguen al cliente sin importar el tópico.
                        mqttClient.publishes(MqttGlobalPublishFilter.ALL) { publish ->
                            val topic = publish.topic.toString()
                            //"payloadAsBytes", devuelve el contenido del mensaje en forma de arreglo de bytes
                            val valor = String(publish.payloadAsBytes, Charsets.UTF_8)
                            recibido = "$topic = $valor"
                        }
                    } else {
                        conexion = "Error: ${ex.message}"
                    }
                }
        }
    }

    Column(modifier = Modifier.padding(30.dp)) {
        Text("Conexión: $conexion")
        Spacer(Modifier.height(20.dp))

        // Botón de encender/apagar
        // Operador de llamada segura "?", evita un NullPointerException
        // Si client no es null, llama a publishWith(). Si es null, simplemente devuelve null y no hace nada
        Button(onClick = {
            client?.publishWith()
                ?.topic("control-led")
                // "1" encender, "0" apagar
                // "UTF_8.encode" convierte un texto en un arreglo de bytes (ByteBuffer) usando la codificación UTF‑8
                // (estándar para transmitir datos en protocolo MQTT)
                ?.payload(UTF_8.encode("1"))
                ?.send()
            publicacion = "Publicado en control-led (encender)"
        }) {
            Text("Encender LED")
        }



        Spacer(Modifier.height(10.dp))

        Button(onClick = {
            client?.publishWith()
                ?.topic("control-led")
                ?.payload(UTF_8.encode("0"))
                ?.send()
            publicacion = "Publicado en control-led (apagar)"
        }) {
            Text("Apagar LED")
        }

        Spacer(Modifier.height(20.dp))

        // Botón para mostrar valor recibido
        Button(onClick = {
            publicacion = "Último valor recibido: $recibido"
        }) {
            Text("Mostrar valor recibido")
        }

        Spacer(Modifier.height(20.dp))
        Text("Publicación: $publicacion")
        Spacer(Modifier.height(20.dp))
        Text("Recibido: $recibido")
    }
}