package com.example.pinkiepieapp

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface ProductDao {
    @Query("SELECT * FROM products")
    suspend fun getAll(): List<Product>

    @Query("SELECT * FROM products WHERE category = :cat")
    suspend fun getByCategory(cat: String): List<Product>

    @Query("SELECT id FROM products WHERE id LIKE :prefix")
    suspend fun getIdsByPrefix(prefix: String): List<String>

    @Insert
    suspend fun insert(product: Product)

    @Update
    suspend fun update(product: Product)

    @Delete
    suspend fun delete(product: Product)
}