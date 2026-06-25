package com.example.pinkiepieapp

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

class ProductAdapter(
    private val context: Context,
    private val dataSource: List<Product>
) : BaseAdapter() {

    private val inflater: LayoutInflater =
        context.getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater

    override fun getCount(): Int = dataSource.size

    override fun getItem(position: Int): Any = dataSource[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val view = convertView ?: inflater.inflate(R.layout.item_product, parent, false)
        val product = getItem(position) as Product

        // Привязка элементов разметки согласно предоставленному XML
        val tvName = view.findViewById<TextView>(R.id.tvName)
        val tvIngredients = view.findViewById<TextView>(R.id.tvIngredients)
        val tvPrice = view.findViewById<TextView>(R.id.tvPrice)
        val btnOrder = view.findViewById<Button>(R.id.btnOrder)

        tvName.text = product.name
        tvIngredients.text = product.ingredients ?: ""

        // Отображение цены с учетом возможной скидки на плитке товара
        val discount = product.discount ?: 0.0
        if (discount > 0.0) {
            val discountedPrice = product.price * (1.0 - discount)
            tvPrice.text = String.format("%.2f руб. (скидка %.0f%%)", discountedPrice, discount * 100)
        } else {
            tvPrice.text = "${product.price} руб."
        }

        // Обработчик нажатия на кнопку "ЗАКАЗАТЬ"
        btnOrder.setOnClickListener {
            MainActivity.addToCart(product)
            Toast.makeText(context, "${product.name} добавлен в корзину!", Toast.LENGTH_SHORT).show()
        }

        return view
    }
}