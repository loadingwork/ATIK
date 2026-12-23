package com.kelompok7.atik.eo

import android.content.Context
import android.graphics.Color
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class EoBankForm(
    private val context: Context,
    private val initial: Map<String, String>,
    private val onUploadBankProof: () -> Unit
) {
    val view = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
    }

    private val ui = EoFormUi(context)

    private val edits = linkedMapOf<String, TextInputEditText>()
    private val layouts = linkedMapOf<String, TextInputLayout>()

    private val banks = listOf(
        "Pilih nama bank",
        "BCA",
        "BRI",
        "BNI",
        "Mandiri",
        "BSI",
        "CIMB Niaga",
        "Bank lainnya"
    )

    private val bankSpinner = Spinner(context, Spinner.MODE_DROPDOWN)
    private val customBankGroup = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
    }
    private val bankError = TextView(context).apply {
        textSize = 13f
        setTextColor(Color.rgb(170, 40, 40))
        visibility = View.GONE
        setPadding(0, 0, 0, ui.dp(12))
    }

    init {
        val bankCard = ui.section("Rekening pencairan")
        bankCard.addView(ui.helper("Digunakan untuk menerima hasil penjualan tiket."))

        ui.styleSpinner(bankSpinner)
        addSpinnerRow(bankCard, "Nama bank", bankSpinner)
        bankCard.addView(bankError)

        input(customBankGroup, "bank_other", "Nama bank lainnya")
        bankCard.addView(customBankGroup)

        input(bankCard, "account_number", "Nomor rekening", inputType = InputType.TYPE_CLASS_NUMBER)
        input(bankCard, "account_holder", "Nama pemilik rekening")

        view.addView(bankCard, params(bottom = 16))

        val proofUploaded = initial["doc.bank_proof"] == "tersimpan"
        val proofCard = ui.section("Bukti kepemilikan rekening")

        proofCard.addView(
            ui.helper(
                if (proofUploaded) "Tercatat di sistem · Belum diverifikasi" else "Belum diunggah"
            )
        )

        proofCard.addView(
            ui.helper("Contoh: bagian buku tabungan atau detail rekening (tanpa saldo). JPEG atau PNG, maks 5 MB.")
        )

        proofCard.addView(
            ui.action(if (proofUploaded) "Ganti" else "Unggah", false) {
                onUploadBankProof()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = ui.dp(8)
                gravity = android.view.Gravity.END
            }
        )

        view.addView(proofCard, params(bottom = 20))

        val oldBank = initial["bank_name"].orEmpty().trim()

        val knownBankIndex = banks.indexOfFirst { option ->
            option != banks.first() &&
                option != banks.last() &&
                option.equals(oldBank, ignoreCase = true)
        }

        val selIndex = when {
            oldBank.isBlank() -> 0
            knownBankIndex >= 0 -> knownBankIndex
            else -> banks.lastIndex
        }
        bankSpinner.setSelection(selIndex)

        if (selIndex == banks.lastIndex) {
            customBankGroup.visibility = View.VISIBLE
            edits["bank_other"]?.setText(oldBank)
        }

        bankSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                bankError.visibility = View.GONE
                if (pos == banks.lastIndex) {
                    customBankGroup.visibility = View.VISIBLE
                } else {
                    customBankGroup.visibility = View.GONE
                }
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
    }

    private fun addSpinnerRow(parent: LinearLayout, labelStr: String, spinner: Spinner) {
        val label = TextView(context).apply {
            text = labelStr
            textSize = 14f
            setTextColor(ui.navy)
        }
        spinner.adapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, banks).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

        parent.addView(label, params())
        parent.addView(spinner, params(bottom = 12))
    }

    private fun input(
        parent: LinearLayout,
        key: String,
        title: String,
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
            this.inputType = inputType
            setSingleLine(true)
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

    fun values(): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val pos = bankSpinner.selectedItemPosition
        result["bank_name"] = when {
            pos <= 0 -> ""
            pos == banks.lastIndex -> edits["bank_other"]?.text?.toString().orEmpty().trim()
            else -> banks[pos]
        }
        result["account_number"] = edits["account_number"]?.text?.toString().orEmpty().trim()
        result["account_holder"] = edits["account_holder"]?.text?.toString().orEmpty().trim()
        return result
    }

    fun validate(): Boolean {
        var valid = true
        var firstInvalid: TextInputEditText? = null
        layouts.values.forEach { it.error = null }
        bankError.visibility = View.GONE

        val current = values()

        if (current["bank_name"].orEmpty().isBlank()) {
            if (bankSpinner.selectedItemPosition == banks.lastIndex) {
                layouts["bank_other"]?.error = "Isi nama bank lainnya."
                if (firstInvalid == null) firstInvalid = edits["bank_other"]
            } else {
                bankError.text = "Pilih bank terlebih dahulu."
                bankError.visibility = View.VISIBLE
            }
            valid = false
        }

        val accNum = current["account_number"].orEmpty()
        if (accNum.isBlank()) {
            layouts["account_number"]?.error = "Wajib diisi."
            if (firstInvalid == null) firstInvalid = edits["account_number"]
            valid = false
        } else if (!Regex("^[0-9]{5,30}$").matches(accNum)) {
            layouts["account_number"]?.error = "Nomor rekening harus 5–30 angka."
            if (firstInvalid == null) firstInvalid = edits["account_number"]
            valid = false
        }

        val accHolder = current["account_holder"].orEmpty()
        if (accHolder.isBlank()) {
            layouts["account_holder"]?.error = "Wajib diisi."
            if (firstInvalid == null) firstInvalid = edits["account_holder"]
            valid = false
        }

        firstInvalid?.requestFocus()
        return valid
    }

    private fun params(bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = ui.dp(bottom)
        }
}
