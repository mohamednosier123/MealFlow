package com.app.mealflow.core.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import com.app.mealflow.core.network.MenuDto
import com.app.mealflow.core.network.VendorDto
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

@Entity(tableName="catalog_cache")
data class CachedCatalogPayload(
    @PrimaryKey val cacheKey: String,
    val payload: String,
    val updatedAt: Long
)

@Dao
interface CatalogCacheDao {
    @Query("select payload from catalog_cache where cacheKey=:key limit 1")
    suspend fun get(key: String): String?
    @Insert(onConflict=OnConflictStrategy.REPLACE)
    suspend fun put(value: CachedCatalogPayload)
}

@Entity(tableName="pending_orders")
data class PendingOrderEntity(@PrimaryKey val idempotencyKey: String, val payload: String, val createdAt: Long)

@Dao
interface PendingOrderDao {
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun enqueue(value: PendingOrderEntity)
    @Query("select * from pending_orders order by createdAt asc") suspend fun pending(): List<PendingOrderEntity>
    @Query("delete from pending_orders where idempotencyKey=:key") suspend fun remove(key: String)
    @Query("delete from pending_orders") suspend fun clear()
}

@Database(entities=[CachedCatalogPayload::class,PendingOrderEntity::class],version=2,exportSchema=false)
abstract class CatalogCacheDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogCacheDao
    abstract fun pendingOrderDao(): PendingOrderDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1,2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS pending_orders (idempotencyKey TEXT NOT NULL PRIMARY KEY, payload TEXT NOT NULL, createdAt INTEGER NOT NULL)")
            }
        }
    }
}

/** Room-backed offline read cache. Server prices/quotes remain authoritative for all order placement. */
class CatalogCache(context: Context) {
    private val db=Room.databaseBuilder(context,CatalogCacheDatabase::class.java,"mealflow_catalog.db").addMigrations(CatalogCacheDatabase.MIGRATION_1_2).build()
    private val dao get()=db.catalogDao()
    val pendingOrders get()=db.pendingOrderDao()
    private val json=Json { ignoreUnknownKeys=true }

    suspend fun saveVendors(items: List<VendorDto>) =
        dao.put(CachedCatalogPayload("vendors",json.encodeToString(ListSerializer(VendorDto.serializer()),items),System.currentTimeMillis()))
    suspend fun loadVendors(): List<VendorDto>? = dao.get("vendors")?.let {
        runCatching { json.decodeFromString(ListSerializer(VendorDto.serializer()),it) }.getOrNull()
    }
    suspend fun saveMenu(vendorId: String,menu: MenuDto) =
        dao.put(CachedCatalogPayload("menu:$vendorId",json.encodeToString(MenuDto.serializer(),menu),System.currentTimeMillis()))
    suspend fun loadMenu(vendorId: String): MenuDto? = dao.get("menu:$vendorId")?.let {
        runCatching { json.decodeFromString(MenuDto.serializer(),it) }.getOrNull()
    }
}
