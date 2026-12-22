package pixzel.demo

import arc.graphics.RgbaImage
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO

internal fun captureShowcase(frame: RgbaImage, path: Path) {
    val image = BufferedImage(frame.width, frame.height, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until frame.height) {
        for (x in 0 until frame.width) {
            image.setRGB(x, y, frame.argb(x, y))
        }
    }

    Files.createDirectories(path.toAbsolutePath().parent)
    check(ImageIO.write(image, "png", path.toFile()))
}
