package school.sptech.relatorio;

import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ServidorRelatorio {

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        server.createContext("/servidores/script", exchange -> {
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "POST, OPTIONS");
            exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                try {

                    byte[] arquivo = Files.readAllBytes(Paths.get("molde_server.py"));

                    exchange.getResponseHeaders().add("Content-Type", "application/py");
                    exchange.getResponseHeaders().add("Content-Disposition", "attachment; filename=\"molde_server.py\"");
                    exchange.sendResponseHeaders(200, arquivo.length);

                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(arquivo);
                    }

                } catch (Exception e) {
                    e.printStackTrace();
                    exchange.sendResponseHeaders(500, -1);
                }
            } else {
                exchange.sendResponseHeaders(405, -1);
            }
        });

        server.createContext("/dashboardBruno/relatorio", exchange -> {
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "POST, OPTIONS");
            exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                try {
                    String corpoJson;
                    try (InputStream is = exchange.getRequestBody()) {
                        corpoJson = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                    }

                    String periodo = extrairTexto(corpoJson, "\"periodo\"\\s*:\\s*\"([^\"]*)\"", "mensal");
                    String ano = extrairTexto(corpoJson, "\"ano\"\\s*:\\s*\"([^\"]*)\"", "Atual");
                    String metricaPredominante = extrairTexto(corpoJson, "\"metricaPredominante\"\\s*:\\s*\"([^\"]*)\"", "-");
                    int totalServidores = extrairInteiro(corpoJson, "\"totalServidores\"\\s*:\\s*(\\d+)", 0);
                    int quantidadeMetrica = extrairInteiro(corpoJson, "\"quantidadeMetrica\"\\s*:\\s*(\\d+)", 0);
                    List<String> alertas = extrairListaAlertas(corpoJson);

                    GeradorHtml geradorHtml = new GeradorHtml();
                    ConversorPdf conversorPdf = new ConversorPdf();

                    String html = geradorHtml.gerarHtmlRelatorio(
                            alertas,
                            periodo,
                            ano,
                            totalServidores,
                            metricaPredominante,
                            quantidadeMetrica
                    );
                    byte[] pdfBytes = conversorPdf.converterHtmlParaBytes(html);

                    exchange.getResponseHeaders().add("Content-Type", "application/pdf");
                    exchange.getResponseHeaders().add("Content-Disposition", "attachment; filename=\"relatorio-sentry.pdf\"");
                    exchange.sendResponseHeaders(200, pdfBytes.length);

                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(pdfBytes);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    exchange.sendResponseHeaders(500, -1);
                }
            } else {
                exchange.sendResponseHeaders(405, -1);
            }
        });

        server.start();
        System.out.println("Servidor de relatório rodando em http://localhost:8080/dashboardBruno/relatorio");
    }

    private static String extrairTexto(String json, String regex, String padrao) {
        Matcher m = Pattern.compile(regex).matcher(json);
        return m.find() ? desescaparJson(m.group(1)) : padrao;
    }

    private static int extrairInteiro(String json, String regex, int padrao) {
        Matcher m = Pattern.compile(regex).matcher(json);
        return m.find() ? Integer.parseInt(m.group(1)) : padrao;
    }

    private static List<String> extrairListaAlertas(String json) {
        List<String> resultado = new ArrayList<>();
        Matcher arrayMatcher = Pattern.compile("\"alertas\"\\s*:\\s*\\[(.*?)\\]", Pattern.DOTALL).matcher(json);
        if (!arrayMatcher.find()) {
            return resultado;
        }
        String conteudoArray = arrayMatcher.group(1);
        Matcher itemMatcher = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"").matcher(conteudoArray);
        while (itemMatcher.find()) {
            resultado.add(desescaparJson(itemMatcher.group(1)));
        }
        return resultado;
    }

    private static String desescaparJson(String texto) {
        return texto
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
                .replace("\\n", " ");
    }
}