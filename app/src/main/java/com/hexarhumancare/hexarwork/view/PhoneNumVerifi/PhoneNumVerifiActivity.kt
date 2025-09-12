package com.hexarhumancare.hexarwork.view.PhoneNumVerifi

import android.content.Intent
import android.os.Bundle
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.view.TermsAgree.TermsAgreementActivity

class PhoneNumVerifiActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_phone_number_verification)

        // Handle system back: go to TermsAgreementActivity
        onBackPressedDispatcher.addCallback(this) {
            startActivity(Intent(this@PhoneNumVerifiActivity, TermsAgreementActivity::class.java))
            finish()
        }
    }

}