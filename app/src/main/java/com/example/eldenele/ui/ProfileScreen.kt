package com.example.eldenele.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenderDropdownMenu(selectedGender: String, onGenderSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf("Kadın", "Erkek", "Belirtmek İstemiyorum")
    val focusManager = LocalFocusManager.current

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            value = selectedGender, onValueChange = {}, readOnly = true,
            label = { Text("Cinsiyet") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier.menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { selectionOption ->
                DropdownMenuItem(
                    text = { Text(selectionOption) },
                    onClick = {
                        onGenderSelected(selectionOption)
                        expanded = false
                        focusManager.clearFocus()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BloodTypeDropdown(selected: String, onSelected: (String) -> Unit) {
    var exp by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val bloodTypes = listOf("A+", "A-", "B+", "B-", "AB+", "AB-", "0+", "0-", "Bilinmiyor")

    ExposedDropdownMenuBox(expanded = exp, onExpandedChange = { exp = !exp }) {
        OutlinedTextField(
            value = selected, onValueChange = {}, readOnly = true,
            label = { Text("Kan Grubu") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(exp) },
            modifier = Modifier.menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = exp, onDismissRequest = { exp = false }) {
            bloodTypes.forEach {
                DropdownMenuItem(
                    text = { Text(it) },
                    onClick = {
                        onSelected(it)
                        exp = false
                        focusManager.clearFocus()
                    }
                )
            }
        }
    }
}

@Composable
fun UserInfoScreen(onSave: (String, String, Int, String, String, String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var surname by remember { mutableStateOf("") }
    var ageText by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var healthNote by remember { mutableStateOf("") }
    var bloodtype by remember { mutableStateOf("") }
    var meds by remember { mutableStateOf("") }
    var emergencycontact by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current

    Surface {
        Column(
            modifier = Modifier.fillMaxSize().padding(20.dp).verticalScroll(scrollState),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Afet Ağına Kayıt Ol", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Ad") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(value = surname, onValueChange = { surname = it }, label = { Text("Soyad") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(value = ageText, onValueChange = { ageText = it }, label = { Text("Yaş") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))
            GenderDropdownMenu(selectedGender = gender, onGenderSelected = { gender = it })
            Spacer(modifier = Modifier.height(10.dp))
            BloodTypeDropdown(selected = bloodtype, onSelected = { bloodtype = it })
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(value = meds, onValueChange = { meds = it }, label = { Text("Düzenli İlaçlar") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(value = emergencycontact, onValueChange = { emergencycontact = it }, label = { Text("Acil Durum Kişisi / Telefon Numarası") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(value = healthNote, onValueChange = { healthNote = it }, label = { Text("Sağlık Notu") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(15.dp))
            Button(
                onClick = {
                    focusManager.clearFocus()
                    if (name.isNotBlank() && surname.isNotBlank() && gender.isNotBlank() && healthNote.isNotBlank()) {
                        val age = ageText.toIntOrNull() ?: 0
                        onSave(name.trim(), surname.trim(), age, gender.trim(), healthNote.trim(), bloodtype.trim(), meds.trim(), emergencycontact.trim())
                    }
                },
                modifier = Modifier.fillMaxWidth(0.7f)
            ) { Text("Ağa Katıl") }
        }
    }
}

@Composable
fun ProfileScreen(
    currentName: String, currentSurname: String, currentAge: Int, currentGender: String,
    currentHealthNote: String, currentBloodType: String, currentMeds: String, currentEmergencyContact: String,
    isBlackMode: Boolean, onBlackChange: (Boolean) -> Unit,
    onSave: (String, String, Int, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var surname by remember { mutableStateOf(currentSurname) }
    var ageText by remember { mutableStateOf(if (currentAge == 0) "" else currentAge.toString()) }
    var gender by remember { mutableStateOf(currentGender) }
    var healthNote by remember { mutableStateOf(currentHealthNote) }
    var bloodtype by remember { mutableStateOf(currentBloodType) }
    var meds by remember { mutableStateOf(currentMeds) }
    var emergencycontact by remember { mutableStateOf(currentEmergencyContact) }
    var showSuccessMessage by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current

    Column(modifier = Modifier.fillMaxSize().padding(20.dp).verticalScroll(scrollState), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(modifier = Modifier.height(30.dp))
        Text("Profilimi Düzenle", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(30.dp))
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Siyah Mod", fontWeight = FontWeight.Medium)
            Switch(checked = isBlackMode, onCheckedChange = { onBlackChange(it) })
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Ad") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(value = surname, onValueChange = { surname = it }, label = { Text("Soyad") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(value = ageText, onValueChange = { ageText = it }, label = { Text("Yaş") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(10.dp))
        GenderDropdownMenu(selectedGender = gender, onGenderSelected = { gender = it })
        Spacer(modifier = Modifier.height(10.dp))
        BloodTypeDropdown(selected = bloodtype, onSelected = { bloodtype = it })
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(value = meds, onValueChange = { meds = it }, label = { Text("Düzenli İlaçlar") }, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(value = emergencycontact, onValueChange = { emergencycontact = it }, label = { Text("Acil Durum Kişisi / Telefon Numarası") }, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(value = healthNote, onValueChange = { healthNote = it }, label = { Text("Sağlık Notu") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Spacer(modifier = Modifier.height(15.dp))
        Button(
            onClick = {
                focusManager.clearFocus()
                if (name.isNotBlank() && surname.isNotBlank() && gender.isNotBlank()) {
                    val age = ageText.toIntOrNull() ?: 0
                    onSave(name.trim(), surname.trim(), age, gender.trim(), healthNote.trim(), bloodtype.trim(), meds.trim(), emergencycontact.trim())
                    showSuccessMessage = true
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("Değişiklikleri Kaydet", fontWeight = FontWeight.Bold) }
        if (showSuccessMessage) {
            Spacer(modifier = Modifier.height(10.dp))
            Text("Profil başarıyla güncellendi!", color = Color.Green, fontWeight = FontWeight.Bold)
        }
    }
}