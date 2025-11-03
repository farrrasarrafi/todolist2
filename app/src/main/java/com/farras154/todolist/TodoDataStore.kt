package com.farras154.todolist

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object TodoDataStore { // ← pastikan pakai object, bukan class

    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    suspend fun saveTodoList(context: Context, todoList: List<TodoItem>) = withContext(Dispatchers.IO) {
        try {
            val arr = JSONArray()
            for (t in todoList) {
                val obj = JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("description", t.description)
                    put("deadline", t.deadline?.format(DATE_FORMATTER) ?: "")
                    put("notificationDays", t.notificationDays)
                }
                arr.put(obj)
            }
            val file = File(context.filesDir, "todos.json")
            file.writeText(arr.toString())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun loadTodoList(context: Context): List<TodoItem> = withContext(Dispatchers.IO) {
        try {
            val file = File(context.filesDir, "todos.json")
            if (!file.exists()) return@withContext emptyList<TodoItem>()
            val text = file.readText()
            if (text.isBlank()) return@withContext emptyList<TodoItem>()

            val arr = JSONArray(text)
            val list = mutableListOf<TodoItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optInt("id", i + 1)
                val title = obj.optString("title", "")
                val desc = obj.optString("description", "")
                val deadlineStr = obj.optString("deadline", "")
                val deadline = if (deadlineStr.isNotBlank()) LocalDate.parse(deadlineStr, DATE_FORMATTER) else null
                val notif = obj.optInt("notificationDays", 1)
                list.add(TodoItem(id, title, desc, deadline, notif))
            }
            return@withContext list
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext emptyList<TodoItem>()
        }
    }
}