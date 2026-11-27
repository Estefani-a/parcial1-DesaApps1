package ar.edu.anden

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

data class Robot(val id: String, val sector: String, val battery: Int)

interface FleetApi {
    @GET("fleet") suspend fun read(): List<Robot>
}

private const val CREATE_REVIEWED = "CREATE TABLE reviewed(id TEXT PRIMARY KEY)"

class FleetStore(context: Context) : SQLiteOpenHelper(context, "anden.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE fleet(id TEXT PRIMARY KEY, sector TEXT NOT NULL, battery INTEGER NOT NULL)")
        db.execSQL("INSERT INTO fleet VALUES ('DEMO-01','Taller (muestra)',68)")
        db.execSQL(CREATE_REVIEWED)
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL(CREATE_REVIEWED)
    }

    fun reviewed(): Set<String> = readableDatabase.rawQuery("SELECT id FROM reviewed", null).use { cursor ->
        buildSet {
            while (cursor.moveToNext()) add(cursor.getString(0))
        }
    }

    fun markReviewed(id: String) {
        val values = ContentValues().apply { put("id", id) }
        writableDatabase.insertWithOnConflict("reviewed", null, values, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun read(): List<Robot> = readableDatabase.rawQuery(
        "SELECT id,sector,battery FROM fleet ORDER BY id", null
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) add(Robot(cursor.getString(0), cursor.getString(1), cursor.getInt(2)))
        }
    }

    fun replace(rows: List<Robot>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("fleet", null, null)
            rows.forEach { robot ->
                val values = ContentValues().apply {
                    put("id", robot.id)
                    put("sector", robot.sector)
                    put("battery", robot.battery)
                }
                db.insertOrThrow("fleet", null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}

class InvalidRoundException(message: String) : Exception(message)

class FleetRepository(context: Context) {
    private val store = FleetStore(context)
    private val api = Retrofit.Builder().baseUrl("http://localhost:8765/")
        .addConverterFactory(GsonConverterFactory.create()).build().create(FleetApi::class.java)

    fun local() = store.read()
    fun reviewed() = store.reviewed()
    fun markReviewed(id: String) = store.markReviewed(id)
    suspend fun refresh(): List<Robot> {
        val round = api.read()
        validate(round)
        store.replace(round)
        return local()
    }
    private fun validate(round: List<Robot>) {
        val invalid = round.filter { it.battery !in 0..100 }
        if (invalid.isNotEmpty()) {
            val reason = invalid.joinToString { "${it.id} (${it.battery}%)" }
            throw InvalidRoundException("batería fuera de 0..100 en $reason")
        }
    }
    fun close() = store.close()
}
