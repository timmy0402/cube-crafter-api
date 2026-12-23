package cubecrafter.app.cubecrafterapi.scramble

import org.apache.batik.transcoder.SVGAbstractTranscoder
import org.apache.batik.transcoder.TranscoderInput
import org.apache.batik.transcoder.TranscoderOutput
import org.apache.batik.transcoder.image.PNGTranscoder
import org.springframework.stereotype.Component
import java.io.ByteArrayOutputStream
import java.io.StringReader

@Component
class PngRenderer {
    /** Renders [svg] as a PNG, [width] pixels wide or at the SVG's own size. The aspect ratio is kept. */
    fun render(svg: String, width: Int? = null): ByteArray {
        val transcoder = PNGTranscoder()
        if (width != null) {
            transcoder.addTranscodingHint(SVGAbstractTranscoder.KEY_WIDTH, width.toFloat())
        }
        val png = ByteArrayOutputStream()
        transcoder.transcode(TranscoderInput(StringReader(svg)), TranscoderOutput(png))
        return png.toByteArray()
    }
}
