package com.hexarhumancare.hexarwork.view.TermsAgree

import android.content.Intent
import android.os.Bundle
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.view.PhoneNumVerifi.PhoneNumVerifiActivity

class TermsAgreementActivity : AppCompatActivity() {
    
    private lateinit var termsCheckbox1: CheckBox
    private lateinit var termsCheckbox2: CheckBox
    private lateinit var termsCheckbox3: CheckBox
    private lateinit var termsCheckbox4: CheckBox
    private lateinit var termsCheckbox5: CheckBox
    private lateinit var termsCheckbox6: CheckBox
    
    private lateinit var termsView2: TextView
    private lateinit var termsView3: TextView
    private lateinit var termsView4: TextView
    private lateinit var termsView5: TextView
    private lateinit var termsView6: TextView
    
    private lateinit var termsNext: android.widget.Button
    private lateinit var termsBack: android.widget.Button
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_terms_agreement)
        
        initViews()
        setupClickListeners()
        setupCheckboxListeners()
    }
    
    private fun initViews() {
        // 체크박스들
        termsCheckbox1 = findViewById(R.id.terms_checkbox1)
        termsCheckbox2 = findViewById(R.id.terms_checkbox2)
        termsCheckbox3 = findViewById(R.id.terms_checkbox3)
        termsCheckbox4 = findViewById(R.id.terms_checkbox4)
        termsCheckbox5 = findViewById(R.id.terms_checkbox5)
        termsCheckbox6 = findViewById(R.id.terms_checkbox6)
        
        // 보기 텍스트들
        termsView2 = findViewById(R.id.tv_terms_view2)
        termsView3 = findViewById(R.id.tv_terms_view3)
        termsView4 = findViewById(R.id.tv_terms_view4)
        termsView5 = findViewById(R.id.tv_terms_view5)
        termsView6 = findViewById(R.id.tv_terms_view6)
        
        // 버튼들
        termsNext = findViewById(R.id.terms_next)
        termsBack = findViewById(R.id.terms_back)
    }
    
    private fun setupClickListeners() {
        // 보기 텍스트 클릭 리스너 (간단한 토스트 메시지)
        termsView2.setOnClickListener {
            android.widget.Toast.makeText(this, "서비스 이용 약관 상세보기", android.widget.Toast.LENGTH_SHORT).show()
        }
        
        termsView3.setOnClickListener {
            android.widget.Toast.makeText(this, "개인정보 수집 및 이용 동의 상세보기", android.widget.Toast.LENGTH_SHORT).show()
        }
        
        termsView4.setOnClickListener {
            android.widget.Toast.makeText(this, "민감 정보 수집 및 이용 동의 상세보기", android.widget.Toast.LENGTH_SHORT).show()
        }
        
        termsView5.setOnClickListener {
            android.widget.Toast.makeText(this, "위치 기반 서비스 이용 동의 상세보기", android.widget.Toast.LENGTH_SHORT).show()
        }
        
        termsView6.setOnClickListener {
            android.widget.Toast.makeText(this, "광고성 정보의 수신 동의 약관 상세보기", android.widget.Toast.LENGTH_SHORT).show()
        }
        
        // 다음 버튼
        termsNext.setOnClickListener {
            if (validateTermsAgreement()) {
                // 약관 동의 완료 후 전화번호 인증 화면으로 이동
                val intent = Intent(this, PhoneNumVerifiActivity::class.java)
                startActivity(intent)
                finish()
            }
        }
        
        // 뒤로 버튼
        termsBack.setOnClickListener {
            finish()
        }
    }
    
    private fun setupCheckboxListeners() {
        // 전체 동의 체크박스 리스너
        termsCheckbox1.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                // 전체 동의 시 모든 체크박스 체크
                termsCheckbox2.isChecked = true
                termsCheckbox3.isChecked = true
                termsCheckbox4.isChecked = true
                termsCheckbox5.isChecked = true
                termsCheckbox6.isChecked = true
            } else {
                // 전체 동의 해제 시 모든 체크박스 해제
                termsCheckbox2.isChecked = false
                termsCheckbox3.isChecked = false
                termsCheckbox4.isChecked = false
                termsCheckbox5.isChecked = false
                termsCheckbox6.isChecked = false
            }
        }
        
        // 개별 체크박스들 리스너
        val individualCheckboxes = listOf(termsCheckbox2, termsCheckbox3, termsCheckbox4, termsCheckbox5, termsCheckbox6)
        
        individualCheckboxes.forEach { checkbox ->
            checkbox.setOnCheckedChangeListener { _, _ ->
                // 모든 개별 체크박스가 체크되면 전체 동의도 체크
                val allChecked = individualCheckboxes.all { it.isChecked }
                termsCheckbox1.isChecked = allChecked
            }
        }
    }
    
    private fun validateTermsAgreement(): Boolean {
        // 필수 약관들 체크 (체크박스 2, 3, 4, 5)
        val requiredTerms = listOf(termsCheckbox2, termsCheckbox3, termsCheckbox4, termsCheckbox5)
        val allRequiredChecked = requiredTerms.all { it.isChecked }
        
        if (!allRequiredChecked) {
            Toast.makeText(this, "필수 약관에 동의해주세요.", Toast.LENGTH_SHORT).show()
            return false
        }
        
        return true
    }
    
}
