package com.kelompok7.atik.onboarding

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.kelompok7.atik.R
import android.widget.ImageView

class OnboardingActivity : AppCompatActivity() {

    private lateinit var titleView: TextView
    private lateinit var descriptionView: TextView
    private lateinit var illustrationView: ImageView
    private lateinit var nextButton: MaterialButton
    private lateinit var backButton: MaterialButton
    private lateinit var indicators: List<MaterialCardView>

    private val pages = OnboardingContent.pages
    private var currentPage = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_onboarding)

        bindViews()
        applyWindowInsets()
        restorePage(savedInstanceState)
        setupButtons()
        setupSystemBack()

        renderPage()
    }

    private fun bindViews() {
        titleView = findViewById(R.id.tvOnboardingTitle)
        descriptionView = findViewById(R.id.tvOnboardingDescription)
        illustrationView = findViewById(R.id.imgOnboarding)

        nextButton = findViewById(R.id.btnOnboardingNext)
        backButton = findViewById(R.id.btnOnboardingBack)

        indicators = listOf(
            findViewById(R.id.indicatorOne),
            findViewById(R.id.indicatorTwo),
            findViewById(R.id.indicatorThree)
        )
    }

    private fun applyWindowInsets() {
        val root = findViewById<View>(R.id.onboardingRoot)

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                bars.left,
                bars.top,
                bars.right,
                bars.bottom
            )

            insets
        }

        ViewCompat.requestApplyInsets(root)
    }

    private fun restorePage(savedInstanceState: Bundle?) {
        currentPage = savedInstanceState
            ?.getInt(KEY_CURRENT_PAGE)
            ?.coerceIn(pages.indices)
            ?: 0
    }

    private fun setupButtons() {
        nextButton.setOnClickListener {
            if (currentPage < pages.lastIndex) {
                showPage(currentPage + 1)
            } else {
                closePreview()
            }
        }

        backButton.setOnClickListener {
            showPage(currentPage - 1)
        }
    }

    private fun setupSystemBack() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (currentPage > 0) {
                        showPage(currentPage - 1)
                    } else {
                        closePreview()
                    }
                }
            }
        )
    }

    private fun showPage(index: Int) {
        currentPage = index.coerceIn(pages.indices)
        renderPage()
    }

    private fun renderPage() {
        val page = pages[currentPage]
        val isLastPage = currentPage == pages.lastIndex

        titleView.setText(page.titleRes)
        descriptionView.setText(page.descriptionRes)
        illustrationView.setImageResource(page.illustrationRes)

        backButton.visibility = if (currentPage > 0) {
            View.VISIBLE
        } else {
            View.GONE
        }

        nextButton.setText(
            if (isLastPage) {
                R.string.onboarding_start
            } else {
                R.string.onboarding_next
            }
        )

        updateIndicators()
    }

    private fun updateIndicators() {
        indicators.forEachIndexed { index, indicator ->
            val isSelected = index == currentPage

            val colorRes = if (isSelected) {
                R.color.onboarding_primary
            } else {
                R.color.onboarding_indicator_inactive
            }

            indicator.setCardBackgroundColor(
                ContextCompat.getColor(this, colorRes)
            )

            indicator.layoutParams = indicator.layoutParams.apply {
                width = dpToPixels(if (isSelected) 28 else 8)
            }
        }

        findViewById<View>(R.id.onboardingIndicators).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES

            contentDescription = getString(
                R.string.onboarding_step_description,
                currentPage + 1,
                pages.size
            )
        }
    }

    /**
     * Penutupan untuk tahap preview.
     * Diganti dengan navigasi login setelah halaman login tersedia.
     */
    private fun closePreview() {
        val loginIntent = android.content.Intent(
            this,
            com.kelompok7.atik.auth.LoginActivity::class.java
        )

        startActivity(loginIntent)
        finish()
    }

    private fun dpToPixels(value: Int): Int {
        return (value * resources.displayMetrics.density + 0.5f).toInt()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(KEY_CURRENT_PAGE, currentPage)
        super.onSaveInstanceState(outState)
    }

    companion object {
        private const val KEY_CURRENT_PAGE = "onboarding_current_page"
    }
}