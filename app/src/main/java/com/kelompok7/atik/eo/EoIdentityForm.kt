package com.kelompok7.atik.eo

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.Patterns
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

class EoIdentityForm(
    private val context: Context,
    private val initial: Map<String, String>
) {
    val view = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
    }

    private val ui = EoFormUi(context)

    private val edits = linkedMapOf<String, TextInputEditText>()
    private val layouts = linkedMapOf<String, TextInputLayout>()

    private val types = EoRegistrationRepository.entityTypes

    private val typeLabels = mapOf(
        "individual" to "Perorangan",
        "community" to "Komunitas / Organisasi nonkampus",
        "campus" to "Organisasi kampus",
        "company" to "Perusahaan / Badan usaha",
        "institution" to "Yayasan / Lembaga"
    )

    private val positions = listOf(
        "Pilih jabatan",
        "Pemilik",
        "Ketua",
        "Direktur",
        "Pengurus",
        "Penanggung jawab",
        "Lainnya"
    )

    private val identityCard = ui.section("Profil publik penyelenggara")
    private val contactCard = ui.section("Kontak bantuan publik")
    private val ownerCard = ui.section("Identitas pemilik — Privat")
    private val responsibilityCard = ui.section("Penanggung jawab — Privat")

    private val typeSpinner = Spinner(
        context,
        Spinner.MODE_DROPDOWN
    )

    private val typeError = errorText()
    private val positionError = errorText()

    private val sameName = CheckBox(context).apply {
        minHeight = ui.dp(48)
        buttonTintList = ColorStateList.valueOf(ui.blue)
        setTextColor(ui.navy)
    }

    private val nameHelp = TextView(context).apply {
        textSize = 13f
        setTextColor(ui.muted)
        setPadding(0, 0, 0, ui.dp(12))
    }

    private val positionGroup = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
    }

    private val positionSpinner = Spinner(
        context,
        Spinner.MODE_DROPDOWN
    )

    private var lastType = initial["entity_type"].orEmpty()

    init {
        // --- 1. IDENTITY CARD (Profil publik) ---
        addSpinner(
            identityCard,
            "Jenis penyelenggara",
            typeSpinner,
            listOf("Pilih jenis penyelenggara") +
                types.map { typeLabels[it] ?: it }
        )
        identityCard.addView(typeError)

        input(identityCard, "public_name", "Nama publik penyelenggara")
        identityCard.addView(
            ui.helper("Ditampilkan kepada pembeli. Bukan judul acara."),
            params(bottom = 8)
        )

        input(
            identityCard,
            "description",
            "Tentang penyelenggara",
            multiline = true
        )

        // --- 2. CONTACT CARD (Kontak publik) ---
        contactCard.addView(
            ui.helper("Kontak ini dapat ditampilkan kepada pembeli."),
            params(bottom = 8)
        )

        input(
            contactCard,
            "support_email",
            "Email bantuan pembeli",
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        )

        input(
            contactCard,
            "support_phone",
            "WhatsApp bantuan pembeli",
            inputType = InputType.TYPE_CLASS_PHONE
        )

        // --- 3. OWNER CARD (Identitas pemilik — Privat) ---
        ownerCard.addView(
            ui.helper("Untuk pemeriksaan identitas. Tidak ditampilkan sebagai profil publik."),
            params(bottom = 8)
        )

        input(ownerCard, "legal_name", "Nama resmi penyelenggara")

        ownerCard.addView(sameName, params(bottom = 4))
        ownerCard.addView(nameHelp, params(bottom = 8))

        // --- 4. RESPONSIBILITY CARD (Penanggung jawab — Privat) ---
        input(
            responsibilityCard,
            "responsible_name",
            "Nama lengkap penanggung jawab"
        )

        addSpinner(
            positionGroup,
            "Jabatan penanggung jawab",
            positionSpinner,
            positions
        )

        positionGroup.addView(positionError)
        responsibilityCard.addView(positionGroup, params(bottom = 8))

        input(responsibilityCard, "responsible_position", "Jabatan lainnya")

        // Add cards to root view in correct order
        view.addView(identityCard, params(bottom = 20))
        view.addView(contactCard, params(bottom = 20))
        view.addView(ownerCard, params(bottom = 20))
        view.addView(responsibilityCard, params(bottom = 20))

        typeSpinner.setSelection(
            types.indexOf(initial["entity_type"]).let {
                if (it < 0) 0 else it + 1
            }
        )

        val oldPosition =
            initial["responsible_position"].orEmpty().trim()

        val selectedPosition = when {
            oldPosition.isBlank() -> 0

            oldPosition in positions.drop(1).dropLast(1) ->
                positions.indexOf(oldPosition)

            else -> positions.lastIndex
        }

        positionSpinner.setSelection(selectedPosition)

        if (selectedPosition != positions.lastIndex) {
            edits.getValue("responsible_position").setText("")
        }

        sameName.setOnCheckedChangeListener { _, _ ->
            refreshFields()
        }

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?,
                start: Int,
                count: Int,
                after: Int
            ) = Unit

            override fun onTextChanged(
                s: CharSequence?,
                start: Int,
                before: Int,
                count: Int
            ) = Unit

            override fun afterTextChanged(s: Editable?) {
                applyNameLink()
            }
        }

        edits.getValue("public_name").addTextChangedListener(watcher)
        edits.getValue("legal_name").addTextChangedListener(watcher)

        typeSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    selectedView: View?,
                    position: Int,
                    id: Long
                ) {
                    val currentType = selectedType()

                    if (currentType != lastType) {
                        sameName.isChecked = false
                        lastType = currentType
                    }

                    typeError.visibility = View.GONE
                    refreshFields()
                }

                override fun onNothingSelected(
                    parent: AdapterView<*>?
                ) = Unit
            }

        positionSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    selectedView: View?,
                    position: Int,
                    id: Long
                ) {
                    positionError.visibility = View.GONE
                    refreshFields()
                }

                override fun onNothingSelected(
                    parent: AdapterView<*>?
                ) = Unit
            }

        refreshFields()
    }

    private fun selectedType(): String =
        types.getOrNull(typeSpinner.selectedItemPosition - 1).orEmpty()

    private fun isIndividual(): Boolean =
        selectedType() == "individual"

    private fun applyNameLink() {
        val respInput = edits["responsible_name"]
        val legalInput = edits["legal_name"]

        respInput?.isEnabled = true
        legalInput?.isEnabled = true

        if (!sameName.isChecked) return

        if (isIndividual()) {
            val legalVal = legalInput?.text?.toString().orEmpty()
            if (respInput?.text?.toString().orEmpty() != legalVal) {
                respInput?.setText(legalVal)
            }
        } else {
            val publicVal = edits["public_name"]?.text?.toString().orEmpty()
            if (legalInput?.text?.toString().orEmpty() != publicVal) {
                legalInput?.setText(publicVal)
            }
            legalInput?.isEnabled = false
        }
    }

    private fun refreshFields() {
        val individual = isIndividual()

        layouts["legal_name"]?.hint =
            if (individual) {
                "Nama lengkap sesuai KTP"
            } else {
                "Nama resmi penyelenggara"
            }

        sameName.text =
            if (individual) {
                "Saya menjadi penanggung jawab"
            } else {
                "Nama resmi sama dengan nama publik"
            }

        nameHelp.text =
            if (individual) {
                "Gunakan nama orang sesuai identitas, bukan nama merek."
            } else {
                "Gunakan nama resmi yang dapat dibuktikan. " +
                    "Nama publik dan nama resmi boleh berbeda."
            }

        responsibilityCard.visibility =
            if (individual && sameName.isChecked) View.GONE else View.VISIBLE

        positionGroup.visibility =
            if (individual) View.GONE else View.VISIBLE

        layouts["responsible_position"]?.visibility =
            if (
                !individual &&
                positionSpinner.selectedItemPosition == positions.lastIndex
            ) {
                View.VISIBLE
            } else {
                View.GONE
            }

        applyNameLink()
    }

    fun values(): Map<String, String> {
        val result = edits.mapValues { (_, edit) ->
            edit.text?.toString().orEmpty().trim()
        }.toMutableMap()

        result["entity_type"] = selectedType()

        if (isIndividual() && sameName.isChecked) {
            result["responsible_name"] = result["legal_name"].orEmpty()
        }

        result["responsible_position"] = when {
            isIndividual() -> "Pemilik"

            positionSpinner.selectedItemPosition <= 0 -> ""

            positionSpinner.selectedItemPosition == positions.lastIndex ->
                edits.getValue("responsible_position")
                    .text?.toString().orEmpty().trim()

            else -> positions[positionSpinner.selectedItemPosition]
        }

        return result
    }

    fun validate(): Boolean {
        val current = values()
        var valid = true
        var firstInvalid: TextInputEditText? = null

        layouts.values.forEach { it.error = null }
        typeError.visibility = View.GONE
        positionError.visibility = View.GONE

        if (current["entity_type"].orEmpty().isBlank()) {
            typeError.text = "Pilih jenis penyelenggara."
            typeError.visibility = View.VISIBLE
            valid = false
        }

        val requiredTextFields = if (isIndividual() && sameName.isChecked) {
            listOf("public_name", "legal_name", "description", "support_email", "support_phone")
        } else {
            listOf("public_name", "legal_name", "description", "support_email", "support_phone", "responsible_name")
        }

        requiredTextFields.forEach { key ->
            val value = current[key].orEmpty()

            val message = when {
                value.isBlank() -> "Wajib diisi."

                key == "support_email" &&
                    !Patterns.EMAIL_ADDRESS.matcher(value).matches() ->
                    "Alamat email belum valid."

                else -> null
            }

            if (message != null) {
                layouts[key]?.error = message
                if (firstInvalid == null) {
                    firstInvalid = edits[key]
                }
                valid = false
            }
        }

        if (!isIndividual() && current["responsible_position"].orEmpty().isBlank()) {
            if (positionSpinner.selectedItemPosition == positions.lastIndex) {
                layouts["responsible_position"]?.error =
                    "Isi jabatan penanggung jawab."

                if (firstInvalid == null) {
                    firstInvalid = edits["responsible_position"]
                }
            } else {
                positionError.text = "Pilih jabatan penanggung jawab."
                positionError.visibility = View.VISIBLE
            }

            valid = false
        }

        firstInvalid?.requestFocus()
        return valid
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
            setBoxCornerRadii(
                ui.dp(10).toFloat(),
                ui.dp(10).toFloat(),
                ui.dp(10).toFloat(),
                ui.dp(10).toFloat()
            )
        }

        val edit = TextInputEditText(layout.context).apply {
            id = View.generateViewId()
            isSaveEnabled = false

            this.inputType = if (multiline) {
                inputType or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            } else {
                inputType
            }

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
        parent.addView(layout, params(bottom = 16))
    }

    private fun addSpinner(
        parent: LinearLayout,
        title: String,
        spinner: Spinner,
        options: List<String>
    ) {
        val label = TextView(context).apply {
            text = title
            textSize = 14f
            setTextColor(ui.navy)
        }

        spinner.id = View.generateViewId()
        label.labelFor = spinner.id
        ui.styleSpinner(spinner)

        spinner.adapter = ArrayAdapter(
            context,
            android.R.layout.simple_spinner_item,
            options
        ).apply {
            setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
            )
        }

        parent.addView(label, params(bottom = 2))
        parent.addView(spinner, params(bottom = 12))
    }

    private fun errorText(): TextView =
        TextView(context).apply {
            textSize = 13f
            setTextColor(Color.rgb(170, 40, 40))
            visibility = View.GONE
            setPadding(0, 0, 0, ui.dp(12))
        }

    private fun params(
        bottom: Int = 0
    ): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = ui.dp(bottom)
        }
}
