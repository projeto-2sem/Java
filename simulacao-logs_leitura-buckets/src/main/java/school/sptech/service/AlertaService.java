package school.sptech.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import school.sptech.Auxiliar;
import school.sptech.model.Servidor;

import java.io.IOException;
import java.util.List;

public class AlertaService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public AlertaService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = new ObjectMapper();
    }

    public void processarAlertasJiraEBanco(
            List<String> alertas,
            List<Servidor> servidores,
            Auxiliar metodo) {

        String url = System.getenv("JIRA_URL");
        String email = System.getenv("JIRA_EMAIL");
        String token = System.getenv("JIRA_TOKEN");

        System.out.println("[DEBUG] URL configurada: " + (url != null));
        System.out.println("[DEBUG] Email configurado: " + (email != null));
        System.out.println("[DEBUG] Token configurado: " + (token != null));

        if (url == null || email == null || token == null) {
            System.err.println("[ERRO] Configure as variáveis de ambiente do Jira.");
            return;
        }

        metodo.mensagem("[TRACE] Criando ocorrencia no Jira", 3);

        Jira jira = new Jira(url, email, token);

        for (String alerta : alertas) {
            try {
                String prioridade = "Medium";
                String tipoAlertaBanco = "atencao";

                if (alerta.startsWith("[CRITICO]")) {
                    prioridade = "Highest";
                    tipoAlertaBanco = "critico";
                }

                String resposta = jira.createIssue(
                        "KAN",
                        alerta,
                        alerta,
                        "Task",
                        prioridade
                );
                System.out.println("[INFO] Ocorrencia criada no Jira: " + resposta);

                String jiraKey = objectMapper
                        .readTree(resposta)
                        .path("key")
                        .asText();

                String[] partes = alerta.split(" em ");

                String componenteBruto = partes[0].replace("[CRITICO] ", "")
                        .replace("[ALERTA] ", "");

                String componente = normalizarComponente(componenteBruto);

                String mac = partes[1].split("\\(MAC: ")[1].replace(")", "").trim();

                Integer idServidor = buscarIdServidorPorMac(servidores, mac);

                if (idServidor == null) {
                    System.out.println("[ERRO] Servidor não encontrado no banco pelo MAC: " + mac);
                    continue;
                }

                salvarAlertaNoBanco(
                        idServidor,
                        componente,
                        tipoAlertaBanco,
                        jiraKey,
                        alerta,
                        prioridade
                );

            } catch (IOException e) {
                System.err.println("[ERRO] Falha de comunicacao com o Jira: " + e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("[ERRO] Criacao da ocorrencia interrompida.");
                break;
            } catch (RuntimeException e) {
                System.err.println("[ERRO] Jira retornou um erro: " + e.getMessage());
            }
        }
    }

    public void salvarAlertaNoBanco(
            Integer idServidor,
            String componente,
            String tipoAlerta,
            String jiraKey,
            String descricao,
            String prioridade) {

        String sql = "INSERT INTO alertas " +
                "(servidorId, componente, tipo_alerta, jira_key, descricao, prioridade) " +
                "VALUES (?, ?, ?, ?, ?, ?)";

        try {
            System.out.println("[DEBUG BANCO] " +
                    jdbcTemplate.queryForMap(
                            "SELECT DATABASE() AS banco, @@hostname AS servidor, @@port AS porta"
                    ));

            jdbcTemplate.update(
                    sql,
                    idServidor,
                    componente,
                    tipoAlerta,
                    jiraKey,
                    descricao,
                    prioridade
            );

            System.out.println("[INFO] Alerta salvo no banco: " + jiraKey);

        } catch (Exception e) {
            System.err.println("[ERRO] Falha ao salvar alerta no banco: " + e.getMessage());
        }
    }

    private String normalizarComponente(String componenteBruto) {
        String componente = componenteBruto.toLowerCase();

        if (componente.contains("cpu")) {
            return "cpu";
        } else if (componente.contains("memoria")) {
            return "ram";
        } else if (componente.contains("disco")) {
            return "disco";
        }
        return componente;
    }

    private Integer buscarIdServidorPorMac(List<Servidor> servidores, String mac) {
        for (Servidor s : servidores) {
            if (s.getMac().equalsIgnoreCase(mac)) {
                return s.getIdServidor();
            }
        }
        return null;
    }
}