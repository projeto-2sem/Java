package school.sptech.config;

import org.apache.commons.dbcp2.BasicDataSource;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

public class ConexaoBanco {

    private final DataSource fonteDados;
    private final JdbcTemplate jdbcTemplate;

    public ConexaoBanco() {
        String host = System.getenv("DB_HOST");
        String porta = System.getenv("DB_PORT");
        String banco = System.getenv("DB_NAME");
        String usuario = System.getenv("DB_USER");
        String senha = System.getenv("DB_PASSWORD");

        BasicDataSource fonteDadosBasica = new BasicDataSource();

        fonteDadosBasica.setUrl(
                "jdbc:mysql://" + host + ":" + porta + "/" + banco
        );

        fonteDadosBasica.setUsername(usuario);
        fonteDadosBasica.setPassword(senha);

        this.fonteDados = fonteDadosBasica;
        this.jdbcTemplate = new JdbcTemplate(fonteDados);
    }

    public DataSource getFonteDados() {
        return fonteDados;
    }

    public JdbcTemplate getJdbcTemplate() {
        return jdbcTemplate;
    }
}