package com.example.pinkiepieapp

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class Product(
    @PrimaryKey val id: String,
    val category: String,
    val name: String,
    val price: Double,
    val weight: Int,
    val ingredients: String?,
    val stock: Int,
    val nutrition: String?,
    val discount: Double? = 0.0
)

