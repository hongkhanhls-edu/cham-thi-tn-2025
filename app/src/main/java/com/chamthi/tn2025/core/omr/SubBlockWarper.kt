package com.chamthi.tn2025.core.omr

import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.hypot
import kotlin.math.max

data class SubWarpResult(
    val warpedMat: Mat,
    val invTransform: Mat
)

object SubBlockWarper {

    fun warpSubRegionWithTransform(srcMat: Mat, pTL: Point, pTR: Point, pBR: Point, pBL: Point): SubWarpResult? {
        val widthTop = hypot(pTR.x - pTL.x, pTR.y - pTL.y)
        val widthBottom = hypot(pBR.x - pBL.x, pBR.y - pBL.y)
        val maxW = max(widthTop, widthBottom).toInt().coerceAtLeast(50)

        val heightLeft = hypot(pBL.x - pTL.x, pBL.y - pTL.y)
        val heightRight = hypot(pBR.x - pTR.x, pBR.y - pTR.y)
        val maxH = max(heightLeft, heightRight).toInt().coerceAtLeast(50)

        val srcPoints = MatOfPoint2f(pTL, pTR, pBR, pBL)
        val dstPoints = MatOfPoint2f(
            Point(0.0, 0.0),
            Point(maxW.toDouble(), 0.0),
            Point(maxW.toDouble(), maxH.toDouble()),
            Point(0.0, maxH.toDouble())
        )

        var transform: Mat? = null
        val invTransform = Mat()
        val warped = Mat()
        var success = false
        try {
            transform = Imgproc.getPerspectiveTransform(srcPoints, dstPoints)
            val det = Core.invert(transform, invTransform)
            if (kotlin.math.abs(det) < 1e-6) {
                return null
            }
            Imgproc.warpPerspective(srcMat, warped, transform, Size(maxW.toDouble(), maxH.toDouble()), Imgproc.INTER_LINEAR)
            if (warped.empty()) {
                return null
            }
            success = true
            return SubWarpResult(warped, invTransform)
        } finally {
            transform?.release()
            srcPoints.release()
            dstPoints.release()
            if (!success) {
                invTransform.release()
                warped.release()
            }
        }
    }

    fun warpSubRegion(srcMat: Mat, pTL: Point, pTR: Point, pBR: Point, pBL: Point): Mat? {
        val res = warpSubRegionWithTransform(srcMat, pTL, pTR, pBR, pBL) ?: return null
        res.invTransform.release()
        return res.warpedMat
    }
}
