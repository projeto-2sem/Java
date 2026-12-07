package school.sptech.relatorio;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

public class ConversorPdf {

    public void converterHtmlParaPdf(String html, String nomeArquivo) {
        try (OutputStream arquivo = new FileOutputStream(nomeArquivo)) {
            renderizar(html, arquivo);
        } catch (IOException e) {
            System.out.println("Erro ao gerar o PDF: " + e.getMessage());
        }
    }

    public byte[] converterHtmlParaBytes(String html) throws IOException {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            renderizar(html, baos);
            return baos.toByteArray();
        }
    }

    private void renderizar(String html, OutputStream saida) throws IOException {
        PdfRendererBuilder builder = new PdfRendererBuilder();
        builder.useFastMode();
        builder.withHtmlContent(html, null);
        builder.toStream(saida);
        builder.run();
    }
}