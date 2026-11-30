package com.orbytum.api.configuration;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class RemocaoCoordenadorInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(RemocaoCoordenadorInitializer.class);
    private static final String[] TABELAS = {"grupoxusuario", "convite_grupo", "projetoxusuario"};

    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public void run(String... args) {
        for (String tabela : TABELAS) {
            int convertidos = jdbcTemplate.update(
                    "UPDATE " + tabela + " SET nivel = 'PESQUISADOR' WHERE nivel = 'COORDENADOR'");
            if (convertidos > 0) {
                logger.info("Perfil Coordenador removido: {} registro(s) de {} convertido(s) para PESQUISADOR.",
                        convertidos, tabela);
            }
            jdbcTemplate.execute("ALTER TABLE " + tabela + " DROP CONSTRAINT IF EXISTS " + tabela + "_nivel_check");
            jdbcTemplate.execute("ALTER TABLE " + tabela + " ADD CONSTRAINT " + tabela
                    + "_nivel_check CHECK (nivel IN ('LIDER', 'PESQUISADOR', 'COLABORADOR'))");
        }
    }
}
