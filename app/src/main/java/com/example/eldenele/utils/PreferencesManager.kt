package com.example.eldenele.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.eldenele.models.MessageData
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.UUID

class PreferencesManager(context: Context) {
    private val userPrefs: SharedPreferences = context.getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
    private val chatPrefs: SharedPreferences = context.getSharedPreferences("chat_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun getSavedBlackMode(): Boolean = userPrefs.getBoolean("black_mode", false)
    fun saveBlackMode(isBlackMode: Boolean) = userPrefs.edit { putBoolean("black_mode", isBlackMode) }

    fun getUserId(): String {
        var id = userPrefs.getString("user_id", "") ?: ""
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString()
            userPrefs.edit { putString("user_id", id) }
        }
        return id
    }

    fun saveUserData(name: String, surname: String, age: Int, gender: String, health: String, blood: String, meds: String, contact: String) {
        userPrefs.edit {
            putString("name", name)
            putString("surname", surname)
            putInt("age", age)
            putString("gender", gender)
            putString("health_note", health)
            putString("blood_type", blood)
            putString("medications", meds)
            putString("emergency_contact", contact)
        }
    }

    fun getUserData(): Map<String, Any> {
        return mapOf(
            "name" to (userPrefs.getString("name", "") ?: ""),
            "surname" to (userPrefs.getString("surname", "") ?: ""),
            "age" to userPrefs.getInt("age", 0),
            "gender" to (userPrefs.getString("gender", "") ?: ""),
            "health_note" to (userPrefs.getString("health_note", "") ?: ""),
            "blood_type" to (userPrefs.getString("blood_type", "") ?: ""),
            "medications" to (userPrefs.getString("medications", "") ?: ""),
            "emergency_contact" to (userPrefs.getString("emergency_contact", "") ?: "")
        )
    }

    fun saveConversations(conversations: Map<String, List<MessageData>>, contactNames: Map<String, String>) {
        chatPrefs.edit {
            putString("history", gson.toJson(conversations))
            putString("contacts", gson.toJson(contactNames))
        }
    }

    fun loadConversations(conversationsMap: MutableMap<String, List<MessageData>>, contactNamesMap: MutableMap<String, String>) {
        val jsonMsgs = chatPrefs.getString("history", null)
        if (jsonMsgs != null) {
            val type = object : TypeToken<Map<String, List<MessageData>>>() {}.type
            val map: Map<String, List<MessageData>> = gson.fromJson(jsonMsgs, type)
            map.forEach { (id, msgs) -> conversationsMap[id] = msgs }
        }

        val jsonNames = chatPrefs.getString("contacts", null)
        if (jsonNames != null) {
            val type = object : TypeToken<Map<String, String>>() {}.type
            val map: Map<String, String> = gson.fromJson(jsonNames, type)
            map.forEach { (id, name) -> contactNamesMap[id] = name }
        }
    }
}