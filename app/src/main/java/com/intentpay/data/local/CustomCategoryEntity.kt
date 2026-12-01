package com.intentpay.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import com.intentpay.domain.models.CategoryItem
import com.intentpay.domain.models.CategoryKeys
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "custom_categories",
    indices = [Index(value = ["name"], unique = true)]
)
data class CustomCategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val colorHex: Long
) {
    fun toItem() = CategoryItem(
        key = CategoryKeys.custom(id),
        displayName = name,
        colorHex = colorHex,
        builtIn = false
    )
}

@Dao
interface CustomCategoryDao {
    @Query("SELECT * FROM custom_categories ORDER BY id ASC")
    fun getAll(): Flow<List<CustomCategoryEntity>>

    @Query("SELECT * FROM custom_categories ORDER BY id ASC")
    suspend fun getAllSync(): List<CustomCategoryEntity>

    @Insert
    suspend fun insert(category: CustomCategoryEntity): Long

    @Update
    suspend fun update(category: CustomCategoryEntity): Int

    @Query("DELETE FROM custom_categories WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
