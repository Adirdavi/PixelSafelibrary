package com.classy.pixelsafelibrary.views

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

class EntropyCompareView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var originalBitmap: Bitmap? = null
    private var encodedBitmap: Bitmap? = null
    private var entropyBitmap: Bitmap? = null

    var isEntropyMode: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private var sliderX: Float = 0.5f // Ratio from 0.0 to 1.0
    private var isDragging = false

    private val sliderPaint = Paint().apply {
        color = Color.parseColor("#B2FFFFFF") // Soft semi-transparent white line
        strokeWidth = 4f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }

    private val handlePaint = Paint().apply {
        color = Color.parseColor("#7C3AED") // Violet 600
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val handleBorderPaint = Paint().apply {
        color = Color.WHITE
        strokeWidth = 3f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }

    private val textPaint = Paint().apply {
        color = Color.parseColor("#F1F1F6") // Light text on dark bg
        textSize = 32f
        textAlign = Paint.Align.CENTER
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val bgTextPaint = Paint().apply {
        color = Color.parseColor("#CC1A1A2E") // 80% dark surface backdrop
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Set slider to middle on start
        sliderX = w.toFloat() / 2f
    }

    fun setBitmaps(original: Bitmap, encoded: Bitmap) {
        this.originalBitmap = original
        this.encodedBitmap = encoded
        this.entropyBitmap = generateEntropyBitmap(original, encoded)
        invalidate()
    }

    private fun generateEntropyBitmap(original: Bitmap, encoded: Bitmap): Bitmap {
        val width = original.width
        val height = original.height
        val entropy = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        val pixelsOrig = IntArray(width * height)
        val pixelsEnc = IntArray(width * height)
        original.getPixels(pixelsOrig, 0, width, 0, 0, width, height)
        encoded.getPixels(pixelsEnc, 0, width, 0, 0, width, height)

        val pixelsEntropy = IntArray(width * height)
        val highlightColor = 0xFFA855F7.toInt() // Violet highlight
        val baseColor = 0xFF1A1A2E.toInt()      // Dark surface base

        for (i in pixelsOrig.indices) {
            // Compare pixel color values to identify LSB modifications
            if (pixelsOrig[i] != pixelsEnc[i]) {
                pixelsEntropy[i] = highlightColor
            } else {
                pixelsEntropy[i] = baseColor
            }
        }

        entropy.setPixels(pixelsEntropy, 0, width, 0, 0, width, height)
        return entropy
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val orig = originalBitmap ?: return
        val enc = encodedBitmap ?: return
        val entr = entropyBitmap ?: return

        // Compute scaling to fit the view bounds centered
        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()

        val bitmapWidth = orig.width.toFloat()
        val bitmapHeight = orig.height.toFloat()

        val scale = minOf(viewWidth / bitmapWidth, viewHeight / bitmapHeight)
        val dx = (viewWidth - bitmapWidth * scale) / 2f
        val dy = (viewHeight - bitmapHeight * scale) / 2f

        val destRect = RectF(dx, dy, dx + bitmapWidth * scale, dy + bitmapHeight * scale)
        val srcRect = Rect(0, 0, orig.width, orig.height)

        // Clip original image drawing to the left of the slider
        canvas.save()
        canvas.clipRect(0f, 0f, sliderX, viewHeight)
        canvas.drawBitmap(orig, srcRect, destRect, null)
        canvas.restore()

        // Clip encoded / entropy image drawing to the right of the slider
        canvas.save()
        canvas.clipRect(sliderX, 0f, viewWidth, viewHeight)
        if (isEntropyMode) {
            canvas.drawBitmap(entr, srcRect, destRect, null)
        } else {
            canvas.drawBitmap(enc, srcRect, destRect, null)
        }
        canvas.restore()

        // Draw Slider Divider Line
        canvas.drawLine(sliderX, 0f, sliderX, viewHeight, sliderPaint)

        // Draw Slider Handle Circle
        val handleRadius = 28f
        val handleY = viewHeight / 2f
        canvas.drawCircle(sliderX, handleY, handleRadius, handlePaint)
        canvas.drawCircle(sliderX, handleY, handleRadius, handleBorderPaint)

        // Draw Left/Right Help Labels
        val textPadding = 16f
        val textRectHeight = 50f
        
        // Left Label: original
        val leftText = "Original Image"
        val leftTextWidth = textPaint.measureText(leftText)
        val leftTextRect = RectF(16f, 16f, 16f + leftTextWidth + 32f, 16f + textRectHeight)
        canvas.drawRoundRect(leftTextRect, 12f, 12f, bgTextPaint)
        canvas.drawText(leftText, leftTextRect.centerX(), leftTextRect.centerY() + 12f, textPaint)

        // Right Label: encoded or entropy
        val rightText = if (isEntropyMode) "Entropy Heatmap" else "Encoded Image"
        val rightTextWidth = textPaint.measureText(rightText)
        val rightTextRect = RectF(viewWidth - rightTextWidth - 48f, 16f, viewWidth - 16f, 16f + textRectHeight)
        canvas.drawRoundRect(rightTextRect, 12f, 12f, bgTextPaint)
        canvas.drawText(rightText, rightTextRect.centerX(), rightTextRect.centerY() + 12f, textPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                // Check if user clicked near the slider line
                if (Math.abs(event.x - sliderX) < 80f) {
                    isDragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDragging) {
                    sliderX = event.x.coerceIn(0f, width.toFloat())
                    invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
            }
        }
        return super.onTouchEvent(event)
    }
}
