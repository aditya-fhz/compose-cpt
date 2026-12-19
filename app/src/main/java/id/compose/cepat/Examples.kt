package id.compose.cepat

data class Example(val name: String, val code: String)

val examples: List<Example> = listOf(
    Example(
        "Halo",
        """
@Preview
@Composable
fun Halo() {
    var count by remember { mutableStateOf(0) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("👋", fontSize = 56.sp)
        Spacer(Modifier.height(16.dp))
        Text(
            "Halo, Compose!",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Edit kode ini, preview berubah langsung.",
            textAlign = TextAlign.Center,
            color = Color.Gray
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = { count++ }) {
            Text("Diklik ${'$'}count kali")
        }
    }
}
        """.trimIndent()
    ),
    Example(
        "Counter",
        """
@Preview
@Composable
fun Counter() {
    var count by remember { mutableStateOf(0) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Counter", fontSize = 20.sp, color = Color.Gray)
        Text(
            "${'$'}count",
            fontSize = 72.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { count-- }) {
                Text("− Kurang")
            }
            Button(onClick = { count++ }) {
                Text("+ Tambah")
            }
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = { count = 0 }) {
            Text("Reset")
        }
    }
}
        """.trimIndent()
    ),
    Example(
        "Form",
        """
@Preview
@Composable
fun Form() {
    var nama by remember { mutableStateOf("") }
    var notif by remember { mutableStateOf(true) }
    var volume by remember { mutableStateOf(0.5f) }
    var terkirim by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Formulir",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )
        OutlinedTextField(
            value = nama,
            onValueChange = { nama = it },
            label = { Text("Nama") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Notifikasi", modifier = Modifier.weight(1f))
            Switch(
                checked = notif,
                onCheckedChange = { notif = it }
            )
        }
        Text("Volume ${'$'}{(volume * 100).toInt()}%")
        Slider(
            value = volume,
            onValueChange = { volume = it },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { terkirim = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Kirim")
        }
        if (terkirim) {
            Text(
                "Halo, ${'$'}nama! 👋",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
        """.trimIndent()
    ),
    Example(
        "Kartu",
        """
@Preview
@Composable
fun Kartu() {
    var mengikuti by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(
                                MaterialTheme.colorScheme.primary,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "A",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            "Andi Pratama",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("@andi • Android Developer", color = Color.Gray)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Suka bikin UI Android yang ringan dan cepat ⚡")
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("128 Post")
                    Text("4,2 rb Pengikut")
                    Text("310 Mengikuti")
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { mengikuti = !mengikuti },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (mengikuti) "Mengikuti ✓" else "Ikuti")
                }
            }
        }
    }
}
        """.trimIndent()
    ),
    Example(
        "Daftar",
        """
@Preview
@Composable
fun Daftar() {
    val buah = listOf(
        "Apel", "Mangga", "Pisang", "Jeruk",
        "Semangka", "Anggur", "Nanas", "Pepaya"
    )
    var dipilih by remember { mutableStateOf("Apel") }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp)
    ) {
        Text(
            "Daftar Buah",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(buah) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { dipilih = item },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (item == dipilih) "✅" else "🍎",
                            fontSize = 22.sp
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            item,
                            fontWeight = if (item == dipilih)
                                FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Dipilih: ${'$'}dipilih", fontWeight = FontWeight.Bold)
    }
}
        """.trimIndent()
    )
)
