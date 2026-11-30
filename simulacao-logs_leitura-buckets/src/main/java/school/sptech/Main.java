package school.sptech;

import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import school.sptech.config.ConexaoBanco;
import school.sptech.config.S3Provider;
import school.sptech.model.Servidor;
import school.sptech.relatorio.ConversorPdf;
import school.sptech.relatorio.GeradorHtml;
import school.sptech.service.AlertaService;
import school.sptech.service.AnalisadorMedicaoService;
import school.sptech.service.DataLakeService;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class Main {

    private static final String NOME_BUCKET = "amzn-datalake-medalion-sentry";

    public static void main(String[] args) {

        Auxiliar metodo = new Auxiliar();

        ConexaoBanco conexaoBanco = new ConexaoBanco();
        JdbcTemplate jdbcTemplate = conexaoBanco.getJdbcTemplate();

        DataLakeService dataLakeService = new DataLakeService(NOME_BUCKET);
        AnalisadorMedicaoService analisadorService = new AnalisadorMedicaoService(jdbcTemplate);
        AlertaService alertaService = new AlertaService(jdbcTemplate);

        String sql = "SELECT * FROM servidor";

        List<Servidor> servidores = jdbcTemplate.query(
                sql,
                new BeanPropertyRowMapper<>(Servidor.class)
        );

        for (Servidor servidor : servidores) {
            System.out.println(servidor);
        }

        List<String> alertas = new ArrayList<>();

        metodo.mensagem("[INFO] Novo arquivo de leitura registrado");
        metodo.mensagem("[TRACE] Iniciando leitura dos arquivos JSONs", 3);
        metodo.mensagem("[TRACE] Coletando parametros do Banco de Dados", 3);
        metodo.mensagem("[TRACE] Analisando e comparando valores", 3);
        metodo.mensagem("[INFO] Analise completa, realizando diagnostico", 1);

        System.out.println("\n" + "=".repeat(60));
        System.out.println("INICIANDO LEITURA DAS CAMADAS DO DATA LAKE");
        System.out.println("=".repeat(60) + "\n");

        S3Client s3Client = new S3Provider().getS3Client();

        try {
            dataLakeService.listarBucket(s3Client);

            List<String> camadasMedallion = List.of("bronze/", "prata/", "ouro/");

            for (String camada : camadasMedallion) {
                System.out.println("\n" + "=".repeat(60));
                System.out.println(
                        "PROCESSANDO CAMADA "
                                + camada.toUpperCase().replace("/", "")
                );
                System.out.println("=".repeat(60) + "\n");

                dataLakeService.lerConteudoCamada(s3Client, camada);

                List<S3Object> objetos = dataLakeService.listarObjetosCamada(s3Client, camada);

                for (S3Object objeto : objetos) {
                    String s3Key = objeto.key();

                    if (s3Key.equals(camada)) {
                        continue;
                    }

                    String nomeApenasDoArquivo =
                            s3Key.substring(s3Key.lastIndexOf("/") + 1);

                    if (camada.equals("ouro/")
                            && nomeApenasDoArquivo.toLowerCase().endsWith(".json")) {

                        metodo.mensagem(
                                "[INFO] Analisando arquivo " + nomeApenasDoArquivo
                        );

                        String conteudo = dataLakeService.lerConteudoObjeto(s3Client, s3Key);
                        analisadorService.analisarJSON(conteudo, alertas);
                    }
                }
            }

        } catch (Exception e) {
            System.err.println(
                    "[ERRO] Falha na leitura do Data Lake: " + e.getMessage()
            );
            return;

        } finally {
            s3Client.close();
        }

        System.out.println("[DEBUG] Total de alertas encontrados: " + alertas.size());

        if (alertas.isEmpty()) {
            metodo.mensagem("[INFO] Nenhum alerta encontrado.");
        } else {
            for (String alerta : alertas) {
                metodo.mensagem(alerta, 1);
            }
            alertaService.processarAlertasJiraEBanco(alertas, servidores, metodo);
        }

        String nomeArquivo = "relatorio-alertas.pdf";

        GeradorHtml geradorHtml = new GeradorHtml();
        String html = geradorHtml.gerarHtmlRelatorio(alertas);

        ConversorPdf conversorPdf = new ConversorPdf();
        conversorPdf.converterHtmlParaPdf(html, nomeArquivo);

        File arquivo = new File(nomeArquivo);

        if (arquivo.exists()) {
            S3Client s3Relatorio = new S3Provider().getS3Client();
            Integer empresaId = servidores.get(0).getEmpresaId();
            try {
                dataLakeService.fazerUpload(s3Relatorio, "relatorios/"+empresaId+"/", arquivo);
            } finally {
                s3Relatorio.close();
            }
        } else {
            System.out.println("[ERRO] Arquivo PDF não encontrado.");
        }

        metodo.mensagem("[INFO] Processo de analise e criação de ocorrencia completo");
    }
}