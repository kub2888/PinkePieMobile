package com.example.pinkiepieapp

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.GridView
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import coil.ImageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var db: AppDatabase

    private lateinit var frameProducts: View
    private lateinit var frameReports: View
    private lateinit var frameAbout: View
    private lateinit var frameAboutUs: View
    private lateinit var frameCart: View

    private lateinit var gridView: GridView
    private lateinit var spinnerFilter: Spinner
    private lateinit var spinnerSort: Spinner

    // Кнопка навигации меню «гамбургер»
    private lateinit var btnMenu: Button

    private lateinit var btnSelectReport: Button
    private lateinit var tvReportContent: TextView

    // Кнопки сохранения отчетов
    private lateinit var btnSaveTxt: Button
    private lateinit var btnSavePdf: Button

    // Компоненты экрана корзины
    private lateinit var tvCartContent: TextView
    private lateinit var btnClearCart: Button
    private lateinit var btnCheckout: Button

    // Храним выбранный в данный момент отчет
    private var selectedReport: String = "1. ABC-анализ (по потенциальной выручке)"

    // Регистраторы контрактов для создания файлов (Storage Access Framework) [5]
    private val createTxtLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        uri?.let { writeTxtToUri(it) }
    }

    private val createPdfLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { writePdfToUri(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        db = AppDatabase.getDatabase(this)

        initViews()
        setupSpinners()
        setupButtons()
        loadImage()

        // При запуске приложения первой вкладкой открывается "О приложении"
        showAbout()
    }

    private fun initViews() {
        frameProducts = findViewById(R.id.frameProducts)
        frameReports = findViewById(R.id.frameReports)
        frameAbout = findViewById(R.id.frameAbout)
        frameAboutUs = findViewById(R.id.frameAboutUs)
        frameCart = findViewById(R.id.frameCart)

        gridView = findViewById(R.id.gridViewProducts)
        spinnerFilter = findViewById(R.id.spinnerFilter)
        spinnerSort = findViewById(R.id.spinnerSort)

        btnMenu = findViewById(R.id.btnMenu)
        btnSelectReport = findViewById(R.id.btnSelectReport)
        tvReportContent = findViewById(R.id.tvReportContent)

        // Инициализируем кнопки экспорта
        btnSaveTxt = findViewById(R.id.btnSaveTxt)
        btnSavePdf = findViewById(R.id.btnSavePdf)

        // Инициализируем элементы управления корзиной
        tvCartContent = findViewById(R.id.tvCartContent)
        btnClearCart = findViewById(R.id.btnClearCart)
        btnCheckout = findViewById(R.id.btnCheckout)
    }

    private fun setupSpinners() {
        val categories = listOf("Все", "Торты", "Пирожные и капкейки", "Печенье, пряники и вафли", "Конфеты, шоколад и прочее")

        // Расширенный список вариантов двусторонней сортировки
        val sortOptions = listOf(
            "ID (возр.)", "ID (убыв.)",
            "Название (возр.)", "Название (убыв.)",
            "Категория (возр.)", "Категория (убыв.)",
            "Цена (возр.)", "Цена (убыв.)",
            "Остаток (возр.)", "Остаток (убыв.)",
            "Вес (возр.)", "Вес (убыв.)",
            "Скидка (возр.)", "Скидка (убыв.)"
        )

        spinnerFilter.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, categories)
        spinnerSort.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, sortOptions)

        // Слушатель мгновенной фильтрации и сортировки при выборе элемента
        val itemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                // Если мы находимся на вкладке товаров, обновляем список
                if (frameProducts.visibility == View.VISIBLE) {
                    refreshProducts()
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        spinnerFilter.onItemSelectedListener = itemSelectedListener
        spinnerSort.onItemSelectedListener = itemSelectedListener

        // Отображаем выбранный по умолчанию отчет на кнопке выбора
        btnSelectReport.text = selectedReport
    }

    private fun setupButtons() {
        // Привязываем вызов меню навигации к кнопке-гамбургеру
        btnMenu.setOnClickListener { view ->
            showNavigationMenu(view)
        }

        // Кнопка "Применить" (теперь фильтрация и сортировка применяются строго по её нажатию)
        findViewById<Button>(R.id.btnApplyFilter).setOnClickListener { refreshProducts() }

        // Нажатие на кнопку выбора отчета открывает иерархический PopupMenu
        btnSelectReport.setOnClickListener { view ->
            showMultiLevelReportMenu(view)
        }

        // Генерация отчетов выполняется при нажатии на кнопку "Сформировать"
        findViewById<Button>(R.id.btnGenReport).setOnClickListener { generateReport() }

        // Очистить корзину
        btnClearCart.setOnClickListener {
            cartList.clear()
            updateCartDisplay()
            Toast.makeText(this, "Конзину очищена", Toast.LENGTH_SHORT).show()
        }

        // Оформить заказ
        btnCheckout.setOnClickListener {
            if (cartList.isEmpty()) {
                Toast.makeText(this, "Корзина пуста!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Заказ успешно оформлен! Ожидайте подтверждения.", Toast.LENGTH_LONG).show()
                cartList.clear()
                updateCartDisplay()
                showAbout()
            }
        }

        // Слушатели кнопок экспорта файлов
        btnSaveTxt.setOnClickListener {
            val content = tvReportContent.text.toString()
            if (content.isBlank() || content.startsWith("Отчет:")) {
                Toast.makeText(this, "Сначала сформируйте отчет!", Toast.LENGTH_SHORT).show()
            } else {
                // Безопасное имя файла без запрещенных символов
                val safeName = "${selectedReport.replace("/", "_")}.txt"
                createTxtLauncher.launch(safeName)
            }
        }

        btnSavePdf.setOnClickListener {
            val content = tvReportContent.text.toString()
            if (content.isBlank() || content.startsWith("Отчет:")) {
                Toast.makeText(this, "Сначала сформируйте отчет!", Toast.LENGTH_SHORT).show()
            } else {
                val safeName = "${selectedReport.replace("/", "_")}.pdf"
                createPdfLauncher.launch(safeName)
            }
        }
    }

    private fun showNavigationMenu(anchorView: View) {
        val popup = PopupMenu(this, anchorView)
        val menu = popup.menu

        menu.add("🍰 Товары")
        menu.add("📊 Отчеты")
        menu.add("🛒 Корзина")
        menu.add("ℹ️ О приложении")
        menu.add("🏠 О нас")

        popup.setOnMenuItemClickListener { item ->
            when (item.title.toString()) {
                "🍰 Товары" -> showProducts()
                "📊 Отчеты" -> showReports()
                "🛒 Корзина" -> showCart()
                "ℹ️ О приложении" -> showAbout()
                "🏠 О нас" -> showAboutUs()
            }
            true
        }
        popup.show()
    }

    private fun showMultiLevelReportMenu(anchorView: View) {
        val popup = PopupMenu(this, anchorView)
        val menu = popup.menu

        val analyticsSub = menu.addSubMenu("📈 Аналитика")
        analyticsSub.add("1. ABC-анализ (по потенциальной выручке)")
        analyticsSub.add("2. XYZ-анализ (по стабильности остатков)")
        analyticsSub.add("3. KPI: Товары для распродажи (скидка > 0)")

        val priceSub = menu.addSubMenu("💰 Цены и Стоимость")
        priceSub.add("4. Самая прибыльная позиция (цена*остаток)")
        priceSub.add("5. Самый дорогой товар")

        popup.setOnMenuItemClickListener { item ->
            selectedReport = item.title.toString()
            btnSelectReport.text = selectedReport
            true
        }
        popup.show()
    }

    private fun loadImage() {
        val imageView = findViewById<ImageView>(R.id.imgPinkie)
        val request = ImageRequest.Builder(this)
            .data("https://i.pinimg.com/originals/31/8f/3a/318f3aa14c31bfc1b6c1853eec632f7f.png?nii=t")
            .target(imageView)
            .build()
        ImageLoader(this).enqueue(request)
    }

    private fun showProducts() {
        frameProducts.visibility = View.VISIBLE
        frameReports.visibility = View.GONE
        frameAbout.visibility = View.GONE
        frameAboutUs.visibility = View.GONE
        frameCart.visibility = View.GONE
        refreshProducts()
    }

    private fun showReports() {
        frameProducts.visibility = View.GONE
        frameReports.visibility = View.VISIBLE
        frameAbout.visibility = View.GONE
        frameAboutUs.visibility = View.GONE
        frameCart.visibility = View.GONE
    }

    private fun showAbout() {
        frameProducts.visibility = View.GONE
        frameReports.visibility = View.GONE
        frameAbout.visibility = View.VISIBLE
        frameAboutUs.visibility = View.GONE
        frameCart.visibility = View.GONE
    }

    private fun showAboutUs() {
        frameProducts.visibility = View.GONE
        frameReports.visibility = View.GONE
        frameAbout.visibility = View.GONE
        frameAboutUs.visibility = View.VISIBLE
        frameCart.visibility = View.GONE
    }

    private fun showCart() {
        frameProducts.visibility = View.GONE
        frameReports.visibility = View.GONE
        frameAbout.visibility = View.GONE
        frameAboutUs.visibility = View.GONE
        frameCart.visibility = View.VISIBLE
        updateCartDisplay()
    }

    private fun updateCartDisplay() {
        val sb = StringBuilder()
        if (cartList.isEmpty()) {
            sb.append("Ваша корзина пуста.")
        } else {
            sb.appendLine("Список покупок:")
            sb.appendLine("-".repeat(35))
            var totalSum = 0.0
            for (item in cartList) {
                val product = item.first
                val qty = item.second
                val discountFactor = 1.0 - (product.discount ?: 0.0)
                val discountedPrice = product.price * discountFactor
                val sum = discountedPrice * qty
                totalSum += sum

                sb.appendLine("${product.name}")
                if (product.discount != null && product.discount > 0.0) {
                    sb.appendLine(String.format("  %d шт. x %.2f руб. (скидка %.0f%%) = %.2f руб.",
                        qty, discountedPrice, product.discount * 100, sum))
                } else {
                    sb.appendLine(String.format("  %d шт. x %.2f руб. = %.2f руб.", qty, product.price, sum))
                }
            }
            sb.appendLine("-".repeat(35))
            sb.appendLine(String.format("Итого к оплате: %.2f руб.", totalSum))
        }
        tvCartContent.text = sb.toString()
    }

    private fun refreshProducts() {
        CoroutineScope(Dispatchers.IO).launch {
            val filter = spinnerFilter.selectedItem?.toString() ?: "Все"
            val sort = spinnerSort.selectedItem?.toString() ?: "ID (возр.)"

            var data = if (filter == "Все") db.productDao().getAll() else db.productDao().getByCategory(filter)

            // Двусторонняя сортировка по всем параметрам
            data = when (sort) {
                "ID (убыв.)" -> data.sortedByDescending { it.id }
                "Название (возр.)" -> data.sortedBy { it.name }
                "Название (убыв.)" -> data.sortedByDescending { it.name }
                "Категория (возр.)" -> data.sortedBy { it.category }
                "Категория (убыв.)" -> data.sortedByDescending { it.category }
                "Цена (возр.)" -> data.sortedBy { it.price }
                "Цена (убыв.)" -> data.sortedByDescending { it.price }
                "Остаток (возр.)" -> data.sortedBy { it.stock }
                "Остаток (убыв.)" -> data.sortedByDescending { it.stock }
                "Вес (возр.)" -> data.sortedBy { it.weight }
                "Вес (убыв.)" -> data.sortedByDescending { it.weight }
                "Скидка (возр.)" -> data.sortedBy { it.discount ?: 0.0 }
                "Скидка (убыв.)" -> data.sortedByDescending { it.discount ?: 0.0 }
                else -> data.sortedBy { it.id } // "ID (возр.)" по умолчанию
            }

            withContext(Dispatchers.Main) {
                val adapter = ProductAdapter(this@MainActivity, data)
                gridView.adapter = adapter
            }
        }
    }

    private fun generateReport() {
        CoroutineScope(Dispatchers.IO).launch {
            val data = db.productDao().getAll()
            val choice = selectedReport
            val result = StringBuilder()

            val prices = data.map { it.price }.sorted()
            val p33 = prices.getOrElse(prices.size / 3) { 0.0 }
            val p66 = prices.getOrElse(2 * prices.size / 3) { 0.0 }
            fun getTier(price: Double) = if (price <= p33) "(Дешёвый)" else if (price <= p66) "(Средний)" else "(Дорогой)"

            when {
                // 1. ABC-анализ (по потенциальной выручке)
                "1. ABC" in choice -> {
                    val calcData = data.map {
                        Pair(it.name + " " + getTier(it.price), it.price * it.stock)
                    }.sortedByDescending { it.second }

                    val totalRev = calcData.sumOf { it.second }
                    var cumPct = 0.0

                    result.appendLine("--- ABC-АНАЛИЗ (по потенциальной выручке) ---")
                    result.appendLine(String.format("%-30s | %-12s | %-6s | %s", "Товар", "Выручка", "Доля", "Класс"))
                    result.appendLine("-".repeat(65))

                    for (item in calcData) {
                        val pct = if (totalRev > 0) (item.second / totalRev) * 100 else 0.0
                        cumPct += pct
                        val cls = if (cumPct <= 80) 'A' else if (cumPct <= 95) 'B' else 'C'

                        val nameStr = if (item.first.length > 30) item.first.substring(0, 27) + "..." else item.first
                        result.appendLine(String.format("%-30s | %-12.2f | %-5.1f%% | %c", nameStr, item.second, pct, cls))
                    }
                }

                // 2. XYZ-анализ (по остаткам)
                "2. XYZ" in choice -> {
                    val sortedData = data.sortedByDescending { it.stock }
                    result.appendLine("--- XYZ-АНАЛИЗ (по стабильности остатков) ---")
                    result.appendLine(String.format("%-30s | %-10s | %s", "Товар", "Остаток", "Класс"))
                    result.appendLine("-".repeat(55))

                    for (item in sortedData) {
                        val cls = if (item.stock > 30) 'X' else if (item.stock >= 10) 'Y' else 'Z'
                        val nameWithTier = "${item.name} ${getTier(item.price)}"
                        val nameStr = if (nameWithTier.length > 30) nameWithTier.substring(0, 27) + "..." else nameWithTier

                        result.appendLine(String.format("%-30s | %-10d | %c", nameStr, item.stock, cls))
                    }
                }

                // 3. KPI: Товары для распродажи (скидка > 0)
                "3. KPI" in choice -> {
                    result.appendLine("--- KPI: ТОВАРЫ ДЛЯ РАСПРОДАЖИ (Скидка > 0) ---")
                    result.appendLine(String.format("%-30s | %-10s | %s", "Товар", "Цена", "Скидка"))
                    result.appendLine("-".repeat(55))

                    for (item in data) {
                        val disc = item.discount ?: 0.0
                        if (disc > 0.0) {
                            val nameWithTier = "${item.name} ${getTier(item.price)}"
                            val nameStr = if (nameWithTier.length > 30) nameWithTier.substring(0, 27) + "..." else nameWithTier

                            result.appendLine(String.format("%-30s | %-10.2f | %.0f%%", nameStr, item.price, disc * 100))
                        }
                    }
                }

                // 4. Самая прибыльная позиция (цена * остаток)
                "4. Самая прибыльная" in choice -> {
                    val best = data.maxByOrNull { it.price * it.stock }
                    result.appendLine("--- САМАЯ ПРИБЫЛЬНАЯ ПОЗИЦИЯ (Цена * Остаток) ---")
                    if (best != null) {
                        val rev = best.price * best.stock
                        result.appendLine("Товар: ${best.name} ${getTier(best.price)}")
                        result.appendLine(String.format("Потенциальная выручка: %.2f руб.", rev))
                        result.appendLine("Остаток: ${best.stock} шт.")
                        result.appendLine(String.format("Цена: %.2f руб.", best.price))
                    } else {
                        result.appendLine("Данные отсутствуют.")
                    }
                }

                // 5. Самый дорогой товар
                "5. Самый дорогой" in choice -> {
                    val best = data.maxByOrNull { it.price }
                    result.appendLine("--- САМЫЙ ДОРОГОЙ ТОВАР ---")
                    if (best != null) {
                        result.appendLine("Товар: ${best.name} ${getTier(best.price)}")
                        result.appendLine(String.format("Цена: %.2f руб.", best.price))
                    } else {
                        result.appendLine("Данные отсутствуют.")
                    }
                }

                else -> result.appendLine("Отчет: $choice\nНайдено: ${data.size} записей.")
            }

            withContext(Dispatchers.Main) {
                tvReportContent.text = result.toString()
            }
        }
    }

    /**
     * Записывает текстовый отчет по указанному Uri
     */
    private fun writeTxtToUri(uri: Uri) {
        val content = tvReportContent.text.toString()
        try {
            contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(content.toByteArray(Charsets.UTF_8))
            }
            Toast.makeText(this, "Отчет сохранен как TXT", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Ошибка при сохранении TXT: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Формирует системный PDF-документ шрифтом Monospace с переносом страниц и пишет по Uri
     */
    private fun writePdfToUri(uri: Uri) {
        val content = tvReportContent.text.toString()
        val pdfDocument = PdfDocument()

        // Моноширинный шрифт гарантирует, что табличные данные ABC/XYZ-анализа не съедут
        val paint = Paint().apply {
            textSize = 12f
            color = Color.BLACK
            typeface = Typeface.MONOSPACE
        }

        val lines = content.split("\n")
        val pageWidth = 595  // Стандартная ширина листа A4
        val pageHeight = 842 // Стандартная высота листа A4
        val margin = 40f
        val lineSpacing = 16f
        var y = margin

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas = page.canvas

        for (line in lines) {
            // Если текст выходит за пределы текущей страницы A4, начинаем новую страницу
            if (y + lineSpacing > pageHeight - margin) {
                pdfDocument.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdfDocument.startPage(pageInfo)
                canvas = page.canvas
                y = margin
            }
            canvas.drawText(line, margin, y, paint)
            y += lineSpacing
        }

        pdfDocument.finishPage(page)

        try {
            contentResolver.openOutputStream(uri)?.use { outputStream ->
                pdfDocument.writeTo(outputStream)
            }
            Toast.makeText(this, "Отчет сохранен как PDF", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Ошибка при сохранении PDF: ${e.message}", Toast.LENGTH_SHORT).show()
        } finally {
            pdfDocument.close()
        }
    }

    companion object {
        val cartList = mutableListOf<Pair<Product, Int>>()

        fun addToCart(product: Product) {
            val existing = cartList.find { it.first.id == product.id }
            if (existing != null) {
                val index = cartList.indexOf(existing)
                cartList[index] = Pair(existing.first, existing.second + 1)
            } else {
                cartList.add(Pair(product, 1))
            }
        }
    }
}