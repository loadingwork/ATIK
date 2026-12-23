package com.kelompok7.atik.eo

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.util.concurrent.Executors

class EoAddressForm(
    private val context: Context,
    private val initial: Map<String, String>
) {
    val view = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
    }

    private val ui = EoFormUi(context)
    private val regionRepo = IndonesiaRegionRepository()
    private val executor = Executors.newSingleThreadExecutor()

    private val edits = linkedMapOf<String, TextInputEditText>()
    private val layouts = linkedMapOf<String, TextInputLayout>()
    private val spinners = linkedMapOf<String, Spinner>()
    private val regionLists = linkedMapOf<String, MutableList<RegionItem>>()
    private val generations = linkedMapOf<String, Int>()

    var isLoadingRegions = false
        private set

    val sameAddressCheck = CheckBox(context).apply {
        text = "Alamat operasional sama dengan alamat identitas"
        minHeight = ui.dp(48)
        buttonTintList = ColorStateList.valueOf(ui.blue)
        setTextColor(ui.navy)
    }

    private val operationalContainer = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
    }

    private val addressError = TextView(context).apply {
        textSize = 13f
        setTextColor(Color.rgb(170, 40, 40))
        visibility = View.GONE
    }

    init {
        val identityCard = ui.section("Alamat sesuai identitas")
        identityCard.addView(ui.helper("Alamat lengkap hanya untuk verifikasi."))
        buildAddressSection(identityCard, "identity")
        view.addView(identityCard, params(bottom = 16))

        view.addView(sameAddressCheck, params(bottom = 8))
        view.addView(addressError, params(bottom = 12))

        val opCard = ui.section("Alamat operasional")
        buildAddressSection(opCard, "operational")
        operationalContainer.addView(opCard)

        view.addView(operationalContainer, params(bottom = 20))

        sameAddressCheck.setOnCheckedChangeListener { _, checked ->
            setSameAddressVisible(checked)
        }
        setSameAddressVisible(sameAddressCheck.isChecked)
    }

    private fun buildAddressSection(parent: LinearLayout, prefix: String) {
        val provSpinner = Spinner(context, Spinner.MODE_DROPDOWN)
        val citySpinner = Spinner(context, Spinner.MODE_DROPDOWN)
        val distSpinner = Spinner(context, Spinner.MODE_DROPDOWN)
        val villSpinner = Spinner(context, Spinner.MODE_DROPDOWN)

        ui.styleSpinner(provSpinner)
        ui.styleSpinner(citySpinner)
        ui.styleSpinner(distSpinner)
        ui.styleSpinner(villSpinner)

        spinners["$prefix.province"] = provSpinner
        spinners["$prefix.city"] = citySpinner
        spinners["$prefix.district"] = distSpinner
        spinners["$prefix.village"] = villSpinner

        addSpinnerRow(parent, "Provinsi", provSpinner)
        addSpinnerRow(parent, "Kota / Kabupaten", citySpinner)
        addSpinnerRow(parent, "Kecamatan", distSpinner)
        addSpinnerRow(parent, "Kelurahan / Desa", villSpinner)

        input(parent, "$prefix.street_address", "Alamat lengkap (jalan, nomor, RT/RW)", multiline = true)
        input(parent, "$prefix.postal_code", "Kode pos", inputType = InputType.TYPE_CLASS_NUMBER)

        loadProvinces(prefix, provSpinner, citySpinner, distSpinner, villSpinner)
    }

    private fun nextGen(key: String): Int {
        val next = (generations[key] ?: 0) + 1
        generations[key] = next
        return next
    }

    private fun loadProvinces(
        prefix: String,
        provSpinner: Spinner,
        citySpinner: Spinner,
        distSpinner: Spinner,
        villSpinner: Spinner
    ) {
        val initialProv = initial["$prefix.province"].orEmpty()
        val initialCity = initial["$prefix.city"].orEmpty()

        setupSpinner(provSpinner, listOf("Memuat provinsi..."))
        isLoadingRegions = true
        val gen = nextGen("$prefix.province")

        executor.execute {
            val provinces = regionRepo.provinces()
            if (generations["$prefix.province"] != gen) return@execute

            (context as? android.app.Activity)?.runOnUiThread {
                if (generations["$prefix.province"] != gen) return@runOnUiThread
                isLoadingRegions = false

                if (provinces.isEmpty()) {
                    setupSpinner(provSpinner, listOf("Gagal memuat. Ketuk Coba lagi"))
                    addressError.text = "Wilayah belum dapat dimuat. Periksa koneksi dan coba kembali."
                    addressError.visibility = View.VISIBLE
                    provSpinner.setOnClickListener { loadProvinces(prefix, provSpinner, citySpinner, distSpinner, villSpinner) }
                    return@runOnUiThread
                }

                regionLists["$prefix.province"] = provinces.toMutableList()
                val names = listOf("Pilih Provinsi") + provinces.map { it.name }
                setupSpinner(provSpinner, names)

                val selIndex = provinces.indexOfFirst { it.name.equals(initialProv, ignoreCase = true) }
                if (selIndex >= 0) provSpinner.setSelection(selIndex + 1)

                provSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                        regionLists.remove("$prefix.city")
                        regionLists.remove("$prefix.district")
                        regionLists.remove("$prefix.village")
                        setupSpinner(citySpinner, listOf("Pilih Kota / Kabupaten"))
                        setupSpinner(distSpinner, listOf("Pilih Kecamatan"))
                        setupSpinner(villSpinner, listOf("Pilih Kelurahan / Desa"))

                        if (pos > 0 && pos - 1 < provinces.size) {
                            val selectedProv = provinces[pos - 1]
                            loadRegencies(prefix, selectedProv.id, initialCity, citySpinner, distSpinner, villSpinner)
                        }
                    }
                    override fun onNothingSelected(p: AdapterView<*>?) {}
                }
            }
        }
    }

    private fun loadRegencies(
        prefix: String,
        provinceId: String,
        initialCity: String,
        citySpinner: Spinner,
        distSpinner: Spinner,
        villSpinner: Spinner
    ) {
        setupSpinner(citySpinner, listOf("Memuat kota/kabupaten..."))
        isLoadingRegions = true
        val gen = nextGen("$prefix.city")

        executor.execute {
            val regencies = regionRepo.regencies(provinceId)
            if (generations["$prefix.city"] != gen) return@execute

            (context as? android.app.Activity)?.runOnUiThread {
                if (generations["$prefix.city"] != gen) return@runOnUiThread
                isLoadingRegions = false

                if (regencies.isEmpty()) {
                    setupSpinner(citySpinner, listOf("Gagal memuat. Ketuk untuk coba lagi"))
                    return@runOnUiThread
                }

                regionLists["$prefix.city"] = regencies.toMutableList()
                val names = listOf("Pilih Kota / Kabupaten") + regencies.map { it.name }
                setupSpinner(citySpinner, names)

                val selIndex = regencies.indexOfFirst { it.name.equals(initialCity, ignoreCase = true) }
                if (selIndex >= 0) {
                    citySpinner.setSelection(selIndex + 1)
                    val selectedCity = regencies[selIndex]
                    loadDistricts(prefix, selectedCity.id, initial["$prefix.district"].orEmpty(), distSpinner, villSpinner)
                }

                citySpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                        regionLists.remove("$prefix.district")
                        regionLists.remove("$prefix.village")
                        setupSpinner(distSpinner, listOf("Pilih Kecamatan"))
                        setupSpinner(villSpinner, listOf("Pilih Kelurahan / Desa"))

                        if (pos > 0 && pos - 1 < regencies.size) {
                            val selectedCity = regencies[pos - 1]
                            loadDistricts(prefix, selectedCity.id, "", distSpinner, villSpinner)
                        }
                    }
                    override fun onNothingSelected(p: AdapterView<*>?) {}
                }
            }
        }
    }

    private fun loadDistricts(
        prefix: String,
        regencyId: String,
        initialDistrict: String,
        distSpinner: Spinner,
        villSpinner: Spinner
    ) {
        setupSpinner(distSpinner, listOf("Memuat kecamatan..."))
        isLoadingRegions = true
        val gen = nextGen("$prefix.district")

        executor.execute {
            val districts = regionRepo.districts(regencyId)
            if (generations["$prefix.district"] != gen) return@execute

            (context as? android.app.Activity)?.runOnUiThread {
                if (generations["$prefix.district"] != gen) return@runOnUiThread
                isLoadingRegions = false

                if (districts.isEmpty()) {
                    setupSpinner(distSpinner, listOf("Gagal memuat."))
                    return@runOnUiThread
                }

                regionLists["$prefix.district"] = districts.toMutableList()
                val names = listOf("Pilih Kecamatan") + districts.map { it.name }
                setupSpinner(distSpinner, names)

                val selIndex = districts.indexOfFirst { it.name.equals(initialDistrict, ignoreCase = true) }
                if (selIndex >= 0) {
                    distSpinner.setSelection(selIndex + 1)
                    val selectedDist = districts[selIndex]
                    loadVillages(prefix, selectedDist.id, initial["$prefix.village"].orEmpty(), villSpinner)
                }

                distSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                        regionLists.remove("$prefix.village")
                        setupSpinner(villSpinner, listOf("Pilih Kelurahan / Desa"))

                        if (pos > 0 && pos - 1 < districts.size) {
                            val selectedDist = districts[pos - 1]
                            loadVillages(prefix, selectedDist.id, "", villSpinner)
                        }
                    }
                    override fun onNothingSelected(p: AdapterView<*>?) {}
                }
            }
        }
    }

    private fun loadVillages(
        prefix: String,
        districtId: String,
        initialVillage: String,
        villSpinner: Spinner
    ) {
        setupSpinner(villSpinner, listOf("Memuat kelurahan/desa..."))
        isLoadingRegions = true
        val gen = nextGen("$prefix.village")

        executor.execute {
            val villages = regionRepo.villages(districtId)
            if (generations["$prefix.village"] != gen) return@execute

            (context as? android.app.Activity)?.runOnUiThread {
                if (generations["$prefix.village"] != gen) return@runOnUiThread
                isLoadingRegions = false

                if (villages.isEmpty()) {
                    setupSpinner(villSpinner, listOf("Gagal memuat."))
                    return@runOnUiThread
                }

                regionLists["$prefix.village"] = villages.toMutableList()
                val names = listOf("Pilih Kelurahan / Desa") + villages.map { it.name }
                setupSpinner(villSpinner, names)

                val selIndex = villages.indexOfFirst { it.name.equals(initialVillage, ignoreCase = true) }
                if (selIndex >= 0) {
                    villSpinner.setSelection(selIndex + 1)
                }
            }
        }
    }

    private fun setupSpinner(spinner: Spinner, items: List<String>) {
        spinner.adapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, items).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
    }

    private fun addSpinnerRow(parent: LinearLayout, labelStr: String, spinner: Spinner) {
        val label = TextView(context).apply {
            text = labelStr
            textSize = 14f
            setTextColor(ui.navy)
        }
        spinner.minimumHeight = ui.dp(52)

        parent.addView(label, params(bottom = 2))
        parent.addView(spinner, params(bottom = 12))
    }

    private fun input(
        parent: LinearLayout,
        key: String,
        title: String,
        multiline: Boolean = false,
        inputType: Int = InputType.TYPE_CLASS_TEXT
    ) {
        val layout = TextInputLayout(context).apply {
            hint = title
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            boxStrokeColor = ui.blue
            setBoxCornerRadii(ui.dp(10).toFloat(), ui.dp(10).toFloat(), ui.dp(10).toFloat(), ui.dp(10).toFloat())
        }

        val edit = TextInputEditText(layout.context).apply {
            id = View.generateViewId()
            isSaveEnabled = false
            this.inputType = if (multiline) inputType or InputType.TYPE_TEXT_FLAG_MULTI_LINE else inputType
            setSingleLine(!multiline)
            minLines = if (multiline) 3 else 1
            maxLines = if (multiline) 5 else 1
            minHeight = ui.dp(56)
            textSize = 15f
            setTextColor(ui.navy)
            setText(initial[key].orEmpty())
        }

        layout.addView(edit)
        layouts[key] = layout
        edits[key] = edit
        parent.addView(layout, params(bottom = 12))
    }

    fun setSameAddressVisible(same: Boolean) {
        operationalContainer.visibility = if (same) View.GONE else View.VISIBLE
    }

    fun values(): Map<String, String> {
        val result = linkedMapOf<String, String>()

        listOf("identity", "operational").forEach { prefix ->
            listOf("province", "city", "district", "village").forEach { key ->
                val fullKey = "$prefix.$key"
                val spinner = spinners[fullKey]
                val options = regionLists[fullKey]
                val index = (spinner?.selectedItemPosition ?: 0) - 1

                result[fullKey] =
                    if (index >= 0) {
                        options?.getOrNull(index)?.name.orEmpty()
                    } else {
                        ""
                    }
            }

            listOf("street_address", "postal_code").forEach { key ->
                result["$prefix.$key"] =
                    edits["$prefix.$key"]?.text?.toString().orEmpty().trim()
            }
        }

        if (sameAddressCheck.isChecked) {
            EoRegistrationRepository.addressFields.forEach { key ->
                result["operational.$key"] =
                    result["identity.$key"].orEmpty()
            }
        }

        return result
    }

    fun validate(sameAddress: Boolean): Boolean {
        if (isLoadingRegions) {
            addressError.text = "Wilayah masih dimuat. Mohon tunggu sebentar."
            addressError.visibility = View.VISIBLE
            return false
        }

        layouts.values.forEach { it.error = null }
        addressError.visibility = View.GONE

        val current = values()
        val prefixes = if (sameAddress) {
            listOf("identity")
        } else {
            listOf("identity", "operational")
        }

        var valid = true
        var firstInvalid: View? = null
        val missingRegions = mutableListOf<String>()

        val regionLabels = linkedMapOf(
            "province" to "provinsi",
            "city" to "kota/kabupaten",
            "district" to "kecamatan",
            "village" to "kelurahan/desa"
        )

        prefixes.forEach { prefix ->
            val sectionName =
                if (prefix == "identity") "alamat identitas"
                else "alamat operasional"

            regionLabels.forEach { (key, label) ->
                val fullKey = "$prefix.$key"

                if (current[fullKey].orEmpty().isBlank()) {
                    valid = false
                    missingRegions += "$label pada $sectionName"
                    if (firstInvalid == null) {
                        firstInvalid = spinners[fullKey]
                    }
                }
            }

            listOf("street_address", "postal_code").forEach { key ->
                val fullKey = "$prefix.$key"
                val value = current[fullKey].orEmpty()

                val error = when {
                    value.isBlank() -> "Wajib diisi."
                    key == "postal_code" &&
                        !Regex("^[0-9]{5}$").matches(value) ->
                        "Kode pos harus terdiri dari 5 angka."
                    else -> null
                }

                if (error != null) {
                    valid = false
                    layouts[fullKey]?.error = error
                    if (firstInvalid == null) {
                        firstInvalid = edits[fullKey]
                    }
                }
            }
        }

        if (missingRegions.isNotEmpty()) {
            addressError.text =
                "Pilih ${missingRegions.first()}. Jika pilihan belum tersedia, tunggu pemuatan wilayah atau coba kembali."
            addressError.visibility = View.VISIBLE
        }

        firstInvalid?.requestFocus()
        return valid
    }

    fun destroy() {
        executor.shutdown()
    }

    private fun params(bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = ui.dp(bottom)
        }
}
