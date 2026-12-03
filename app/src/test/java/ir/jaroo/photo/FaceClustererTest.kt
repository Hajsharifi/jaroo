package ir.jaroo.photo

import ir.jaroo.data.db.entity.FaceSample
import ir.jaroo.search.VectorCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class FaceClustererTest {

    private fun sample(id: Long, vector: FloatArray) = FaceSample(
        id = id,
        path = "/p$id.jpg",
        faceIndex = 0,
        vector = VectorCodec.encode(vector),
        x = 0,
        y = 0,
        width = 10,
        height = 10
    )

    @Test
    fun groupsSimilarVectorsTogether() {
        val samples = listOf(
            sample(1, floatArrayOf(1f, 0f)),
            sample(2, floatArrayOf(0.99f, 0.01f)),
            sample(3, floatArrayOf(0f, 1f)),
            sample(4, floatArrayOf(0.01f, 0.99f))
        )

        val assignment = FaceClusterer.cluster(samples, threshold = 0.8f)

        assertEquals(assignment[1], assignment[2])
        assertEquals(assignment[3], assignment[4])
        assertNotEquals(assignment[1], assignment[3])
    }

    @Test
    fun emptyInputProducesNoClusters() {
        assertEquals(emptyMap<Long, Int>(), FaceClusterer.cluster(emptyList()))
    }
}
