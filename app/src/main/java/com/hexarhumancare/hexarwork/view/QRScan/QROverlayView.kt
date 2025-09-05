package com.hexarhumancare.hexarwork.view.QRScan

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.hexarhumancare.hexarwork.R

class QROverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint().apply {
        isAntiAlias = true
    }
    
    private val scanFrameSize = 240f * resources.displayMetrics.density
    private val cornerLength = 40f * resources.displayMetrics.density
    private val cornerWidth = 8f * resources.displayMetrics.density
    
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        val width = width.toFloat()
        val height = height.toFloat()
        
        // 스캔 프레임의 중앙 위치 계산
        val centerX = width / 2
        val centerY = height / 2
        val frameLeft = centerX - scanFrameSize / 2
        val frameTop = centerY - scanFrameSize / 2
        val frameRight = centerX + scanFrameSize / 2
        val frameBottom = centerY + scanFrameSize / 2
        
        // 반투명 오버레이 그리기 (스캔 영역 제외)
        paint.color = ContextCompat.getColor(context, R.color.qr_scan_background)
        
        // 상단 영역
        canvas.drawRect(0f, 0f, width, frameTop, paint)
        // 하단 영역
        canvas.drawRect(0f, frameBottom, width, height, paint)
        // 좌측 영역
        canvas.drawRect(0f, frameTop, frameLeft, frameBottom, paint)
        // 우측 영역
        canvas.drawRect(frameRight, frameTop, width, frameBottom, paint)
        
        // 스캔 프레임 모서리 그리기 (둥근 모서리 스타일)
        paint.color = ContextCompat.getColor(context, R.color.hexar_blue)
        paint.strokeWidth = cornerWidth
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        
        // 상단 왼쪽 모서리
        canvas.drawLine(frameLeft, frameTop, frameLeft + cornerLength, frameTop, paint)
        canvas.drawLine(frameLeft, frameTop, frameLeft, frameTop + cornerLength, paint)
        
        // 상단 오른쪽 모서리
        canvas.drawLine(frameRight - cornerLength, frameTop, frameRight, frameTop, paint)
        canvas.drawLine(frameRight, frameTop, frameRight, frameTop + cornerLength, paint)
        
        // 하단 왼쪽 모서리
        canvas.drawLine(frameLeft, frameBottom - cornerLength, frameLeft, frameBottom, paint)
        canvas.drawLine(frameLeft, frameBottom, frameLeft + cornerLength, frameBottom, paint)
        
        // 하단 오른쪽 모서리
        canvas.drawLine(frameRight, frameBottom - cornerLength, frameRight, frameBottom, paint)
        canvas.drawLine(frameRight - cornerLength, frameBottom, frameRight, frameBottom, paint)
        
        // 중앙 십자가 그리기
        val crossSize = 20f * resources.displayMetrics.density
        paint.strokeWidth = 3f * resources.displayMetrics.density
        
        // 가로선
        canvas.drawLine(centerX - crossSize, centerY, centerX + crossSize, centerY, paint)
        // 세로선
        canvas.drawLine(centerX, centerY - crossSize, centerX, centerY + crossSize, paint)
    }
}
