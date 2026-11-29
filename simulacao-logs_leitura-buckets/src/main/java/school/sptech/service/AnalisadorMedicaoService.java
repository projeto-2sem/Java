package school.sptech.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import school.sptech.model.Medicao;

import java.util.List;

public class AnalisadorMedicaoService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper mapper;

    public AnalisadorMedicaoService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.mapper = new ObjectMapper();
    }

    public void analisarJSON(String conteudo, List<String> alertas) {
        JsonNode raiz;

        try {
            raiz = mapper.readTree(conteudo);
        } catch (Exception e) {
            System.out.println("[ERRO] Falha ao ler o JSON: " + e.getMessage());
            return;
        }

        if (raiz == null || raiz.isEmpty()) {
            System.out.println("[INFO] JSON sem dados para analisar.");
            return;
        }

        String sql = "SELECT tm.apelido, " +
                "sm.limiteAtencao AS limiteAtencao, " +
                "sm.limiteCritico AS limiteCritico " +
                "FROM servidor s " +
                "JOIN servidor_medicao sm " +
                "ON sm.servidorId = s.idServidor " +
                "JOIN tipo_medicao tm " +
                "ON tm.idTipoMedicao = sm.tipoMedicaoId " +
                "WHERE s.hostname = ? AND s.mac = ? " +
                "AND sm.ativo = 1";

        JsonNode registros = raiz.isArray()
                ? raiz
                : mapper.createArrayNode().add(raiz);

        for (JsonNode registro : registros) {
            String hostname = registro.path("hostname").asText("");
            String mac = registro.path("mac").asText("");

            if (hostname.isEmpty() || mac.isEmpty()) {
                System.out.println("[ERRO] Registro sem hostname ou MAC.");
                continue;
            }

            List<Medicao> medicoesAtivas = jdbcTemplate.query(
                    sql,
                    new BeanPropertyRowMapper<>(Medicao.class),
                    hostname,
                    mac
            );

            System.out.println("[DEBUG] Hostname do JSON: " + hostname);
            System.out.println("[DEBUG] MAC do JSON: " + mac);

            if (medicoesAtivas.isEmpty()) {
                System.out.println("[INFO] Nenhuma medicao ativa para " + hostname);
                continue;
            }

            for (Medicao medicaoConfig : medicoesAtivas) {
                avaliarMedicao(registro, hostname, mac, medicaoConfig, alertas);
            }
        }
    }

    private void avaliarMedicao(
            JsonNode registro,
            String hostname,
            String mac,
            Medicao medicaoConfig,
            List<String> alertas) {

        String medicao = medicaoConfig.getApelido();
        Double limiteAtencao = medicaoConfig.getLimiteAtencao();
        Double limiteCritico = medicaoConfig.getLimiteCritico();

        String nomeColuna = mapearColunaJson(medicao);

        if (nomeColuna.isEmpty()) {
            System.out.println("[INFO] Medicao sem mapeamento: " + medicao);
            return;
        }

        JsonNode campo = registro.path(nomeColuna);

        if (campo.isMissingNode() || campo.isNull()
                || campo.asText().trim().isEmpty()) {
            System.out.println("[INFO] Campo nao encontrado no JSON: " + nomeColuna);
            return;
        }

        double valor;

        try {
            valor = Double.parseDouble(campo.asText().trim());
        } catch (NumberFormatException e) {
            System.out.println("[ERRO] Valor invalido para " + medicao);
            return;
        }

        String unidade = (medicao.equals("CPU") || medicao.equals("MEMORIA")) ? "%" : " GB";

        System.out.println("[INFO] Servidor: " + hostname + " | Medicao: " + medicao
                + " | Valor: " + valor + unidade);

        if (limiteAtencao == null || limiteCritico == null) {
            System.out.println("[ERRO] Limites nao configurados para " + medicao);
            return;
        }

        if (valor >= limiteCritico) {
            alertas.add("[CRITICO] " + medicao + " em " + valor + unidade + " no servidor " + hostname + " (MAC: " + mac + ")");
        } else if (valor >= limiteAtencao) {
            alertas.add("[ALERTA] " + medicao + " em " + valor + unidade + " no servidor " + hostname + " (MAC: " + mac + ")");
        }
    }

    private String mapearColunaJson(String medicao) {
        return switch (medicao) {
            case "CPU" -> "cpu_percent";
            case "MEMORIA" -> "memory_percent";
            case "DISCO_LEITURA" -> "disk_read_bytes";
            case "DISCO_ESCRITA" -> "disk_write_bytes";
            case "REDE_RECEBIMENTO" -> "net_bytes_recv";
            case "REDE_ENVIO" -> "net_bytes_sent";
            default -> "";
        };
    }
}