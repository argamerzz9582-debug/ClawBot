package com.clawbot.ai.baselib.util

import android.graphics.drawable.GradientDrawable
import android.graphics.Color
import android.view.View

/**
 * Shape Builder Tools class for creating various shapes through code
 * Substitute for Shape Definitions in XML
 */
class ShapeBuilder {
    private var shapeType: Int = GradientDrawable.RECTANGLE
    private var solidColor: Int = Color.TRANSPARENT
    private var strokeColor: Int = Color.TRANSPARENT
    private var strokeWidth: Int = 0
    private var strokeDashWidth: Float = 0f
    private var strokeDashGap: Float = 0f
    private var cornerRadius: Float = 0f
    private var cornerRadii: FloatArray? = null
    private var gradientType: Int = GradientDrawable.LINEAR_GRADIENT
    private var gradientColors: IntArray? = null
    private var gradientOrientation: GradientDrawable.Orientation = GradientDrawable.Orientation.LEFT_RIGHT
    private var gradientCenterX: Float = 0.5f
    private var gradientCenterY: Float = 0.5f
    private var gradientRadius: Float = 0.5f

    /**
     * Set the shape type
     * @param type GradientDrawable.RECTANGLE, GradientDrawable.OVAL, GradientDrawable.LINE, GradientDrawable.RING
     */
    fun setShape(type: Int): ShapeBuilder {
        this.shapeType = type
        return this
    }

    /**
     * Set solid color filling
     * @param color
     */
    fun setSolidColor(color: Int): ShapeBuilder {
        this.solidColor = color
        return this
    }

    /**
     * Set the border
     * @param width
     * @param color Border color
     */
    fun setStroke(width: Int, color: Int): ShapeBuilder {
        this.strokeWidth = width
        this.strokeColor = color
        return this
    }

    /**
     * Set the dotted border
     * @param width
     * @param color Border color
     * @param dashWidth Dotted line length
     * @param dashGap Dotted line spacing
     */
    fun setStroke(width: Int, color: Int, dashWidth: Float, dashGap: Float): ShapeBuilder {
        this.strokeWidth = width
        this.strokeColor = color
        this.strokeDashWidth = dashWidth
        this.strokeDashGap = dashGap
        return this
    }

    /**
     * Set the radius of the rounded corner
     * @param radius Round radius
     */
    fun setCornerRadius(radius: Float): ShapeBuilder {
        this.cornerRadius = radius
        return this
    }

    /**
     * Set the radius of the circle of the four corners
     * @param topLeft Top left corner
     * @param topRight top right
     * @param bottomRight Lower right corner
     * @param bottomLeft Lower left corner
     */
    fun setCornerRadii(topLeft: Float, topRight: Float, bottomRight: Float, bottomLeft: Float): ShapeBuilder {
        this.cornerRadii = floatArrayOf(
            topLeft, topLeft,
            topRight, topRight,
            bottomRight, bottomRight,
            bottomLeft, bottomLeft
        )
        return this
    }

    /**
     * Set up linear gradients
     * @param colors Gradient color array
     * @param orientation
     */
    fun setLinearGradient(colors: IntArray, orientation: GradientDrawable.Orientation): ShapeBuilder {
        this.gradientType = GradientDrawable.LINEAR_GRADIENT
        this.gradientColors = colors
        this.gradientOrientation = orientation
        return this
    }

    /**
     * Set radial gradients
     * @param colors Gradient color array
     * @param centerX Center point X coordinates (0-1)
     * @param centerY Center point Y coordinate (0-1)
     * @param radius Gradient radius (0-1)
     */
    fun setRadialGradient(colors: IntArray, centerX: Float, centerY: Float, radius: Float): ShapeBuilder {
        this.gradientType = GradientDrawable.RADIAL_GRADIENT
        this.gradientColors = colors
        this.gradientCenterX = centerX
        this.gradientCenterY = centerY
        this.gradientRadius = radius
        return this
    }

    /**
     * Set up scan gradients
     * @param colors Gradient color array
     * @param centerX Center point X coordinates (0-1)
     * @param centerY Center point Y coordinate (0-1)
     */
    fun setSweepGradient(colors: IntArray, centerX: Float, centerY: Float): ShapeBuilder {
        this.gradientType = GradientDrawable.SWEEP_GRADIENT
        this.gradientColors = colors
        this.gradientCenterX = centerX
        this.gradientCenterY = centerY
        return this
    }

    /**
     * Building a Drawable
     * @return GradientDrawable object
     */
    fun build(): GradientDrawable {
        val drawable = GradientDrawable()
        
        // Set the shape
        drawable.shape = shapeType
        
        // Set the fill color
        if (gradientColors != null) {
            // If gradients are set, use gradients.
            when (gradientType) {
                GradientDrawable.LINEAR_GRADIENT -> {
                    drawable.colors = gradientColors
                    drawable.orientation = gradientOrientation
                }
                GradientDrawable.RADIAL_GRADIENT -> {
                    drawable.colors = gradientColors
                    drawable.gradientType = GradientDrawable.RADIAL_GRADIENT
                    drawable.setGradientCenter(gradientCenterX, gradientCenterY)
                    drawable.gradientRadius = gradientRadius
                }
                GradientDrawable.SWEEP_GRADIENT -> {
                    drawable.colors = gradientColors
                    drawable.gradientType = GradientDrawable.SWEEP_GRADIENT
                    drawable.setGradientCenter(gradientCenterX, gradientCenterY)
                }
            }
        } else {
            // Otherwise, use pure color filling.
            drawable.setColor(solidColor)
        }
        
        // Set the border
        if (strokeWidth > 0) {
            if (strokeDashWidth > 0 && strokeDashGap > 0) {
                drawable.setStroke(strokeWidth, strokeColor, strokeDashWidth, strokeDashGap)
            } else {
                drawable.setStroke(strokeWidth, strokeColor)
            }
        }
        
        // Set the rounded corner
        if (cornerRadii != null) {
            drawable.cornerRadii = cornerRadii
        } else if (cornerRadius > 0) {
            drawable.cornerRadius = cornerRadius
        }
        
        return drawable
    }

    /**
     * Setting the Background for the View
     * @param view Target View
     */
    fun applyTo(view: View) {
        view.background = build()
    }

    companion object {
        /**
         * Creating a Rectangle
         * @param color Fill the color
         */
        fun rectangle(color: Int): ShapeBuilder {
            return ShapeBuilder().setShape(GradientDrawable.RECTANGLE).setSolidColor(color)
        }

        /**
         * Creating Rounded Rectangles
         * @param color Fill the color
         * @param radius Round radius
         */
        fun roundedRectangle(color: Int, radius: Float): ShapeBuilder {
            return ShapeBuilder().setShape(GradientDrawable.RECTANGLE).setSolidColor(color).setCornerRadius(radius)
        }

        /**
         * Create a rounded rectangle with a border
         * @param fillColor Fill the color
         * @param strokeColor border color
         * @param strokeWidth Benear width
         * @param radius Round radius
         */
        fun roundedBorderedRectangle(fillColor: Int, strokeColor: Int, strokeWidth: Int, radius: Float): ShapeBuilder {
            return ShapeBuilder()
                .setShape(GradientDrawable.RECTANGLE)
                .setSolidColor(fillColor)
                .setStroke(strokeWidth, strokeColor)
                .setCornerRadius(radius)
        }

        /**
         * Creating an ellipse
         * @param color Fill the color
         */
        fun oval(color: Int): ShapeBuilder {
            return ShapeBuilder().setShape(GradientDrawable.OVAL).setSolidColor(color)
        }

        /**
         * Creating a line
         * @param color
         * @param strokeWidth Line width
         */
        fun line(color: Int, strokeWidth: Int): ShapeBuilder {
            return ShapeBuilder().setShape(GradientDrawable.LINE).setSolidColor(color).setStroke(strokeWidth, color)
        }

        /**
         * Create a shape with a border
         * @param fillColor Fill the color
         * @param strokeColor border color
         * @param strokeWidth Benear width
         */
        fun bordered(fillColor: Int, strokeColor: Int, strokeWidth: Int): ShapeBuilder {
            return ShapeBuilder().setShape(GradientDrawable.RECTANGLE).setSolidColor(fillColor).setStroke(strokeWidth, strokeColor)
        }

        /**
         * Creating a linear gradient rectangle
         * @param colors Gradient color array
         * @param orientation
         */
        fun linearGradient(colors: IntArray, orientation: GradientDrawable.Orientation): ShapeBuilder {
            return ShapeBuilder().setShape(GradientDrawable.RECTANGLE).setLinearGradient(colors, orientation)
        }

        /**
         * Creating a radial gradient elliptical
         * @param colors Gradient color array
         * @param centerX Center point X coordinates
         * @param centerY Center point Y coordinates
         * @param radius
         */
        fun radialGradient(colors: IntArray, centerX: Float, centerY: Float, radius: Float): ShapeBuilder {
            return ShapeBuilder().setShape(GradientDrawable.OVAL).setRadialGradient(colors, centerX, centerY, radius)
        }
    }
}