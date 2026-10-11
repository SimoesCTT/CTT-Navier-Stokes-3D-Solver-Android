package com.simoesctt.cttnssolver.solver

/**
 * A 2D slice of |ω| through the physical-space field at one layer.
 * slice[k][j] is the magnitude at physical point (i=kxMid, j, k),
 * i.e. a YZ-plane cut through the middle of the box.
 */
data class LayerSlice(
    val layer: Int,
    val n: Int,
    val slice: DoubleArray,   // length n*n, row-major (j,k)
    val maxMag: Double,       // max |ω| anywhere in the volume at this layer
) {
    companion object {
        fun empty(n: Int, layer: Int = -1) =
            LayerSlice(layer, n, DoubleArray(n * n), 0.0)
    }
}
