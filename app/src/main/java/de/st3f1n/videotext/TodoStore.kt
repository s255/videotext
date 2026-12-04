package de.st3f1n.videotext

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Todo(val id: String, val text: String)

object TodoStore {
    private val lock = Any()

    fun load(context: Context): List<Todo> = synchronized(lock) {
        val file = file(context)
        if (!file.exists()) return emptyList()
        runCatching {
            val array = JSONArray(file.readText())
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    val text = item.getString("text").trim()
                    if (text.isNotEmpty()) add(Todo(item.getString("id"), text))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun add(context: Context, text: String): Todo? {
        val clean = text.trim()
        if (clean.isEmpty()) return null
        val todo = Todo(UUID.randomUUID().toString(), clean)
        synchronized(lock) {
            val items = loadUnlocked(context).toMutableList()
            items.add(0, todo)
            write(context, items)
        }
        return todo
    }

    fun delete(context: Context, id: String) = synchronized(lock) {
        write(context, loadUnlocked(context).filterNot { it.id == id })
    }

    fun replace(context: Context, id: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        synchronized(lock) {
            write(context, loadUnlocked(context).map { if (it.id == id) it.copy(text = clean) else it })
        }
    }

    fun addSteps(context: Context, steps: List<String>) {
        val clean = steps.map { it.trim() }.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return
        synchronized(lock) {
            val items = loadUnlocked(context).toMutableList()
            clean.asReversed().forEach { step ->
                items.add(0, Todo(UUID.randomUUID().toString(), step))
            }
            write(context, items)
        }
    }

    private fun loadUnlocked(context: Context): List<Todo> {
        val file = file(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    add(Todo(item.getString("id"), item.getString("text")))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun write(context: Context, items: List<Todo>) {
        val array = JSONArray()
        items.forEach { todo ->
            array.put(JSONObject().put("id", todo.id).put("text", todo.text))
        }
        val dir = context.applicationContext.filesDir
        val tmp = File(dir, "todos.json.tmp")
        val dest = File(dir, "todos.json")
        tmp.writeText(array.toString())
        if (!tmp.renameTo(dest)) {
            dest.writeText(tmp.readText())
            tmp.delete()
        }
    }

    private fun file(context: Context) = File(context.applicationContext.filesDir, "todos.json")
}
