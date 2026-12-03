package com.orbytum.api;

import com.orbytum.api.models.dto.request.CreateNoticiaRequest;
import com.orbytum.api.models.dto.response.NoticiaPaginadaResponse;
import com.orbytum.api.models.dto.response.NoticiaResponse;
import com.orbytum.api.models.entity.CredenciaisLogin;
import com.orbytum.api.models.entity.Grupo;
import com.orbytum.api.models.entity.Projeto;
import com.orbytum.api.models.entity.Role;
import com.orbytum.api.models.entity.Usuario;
import com.orbytum.api.models.entity.joinColumns.GrupoXUsuario;
import com.orbytum.api.models.entity.joinColumns.ProjetoXUsuario;
import com.orbytum.api.models.enums.AccessLevel;
import com.orbytum.api.models.enums.NivelMembro;
import com.orbytum.api.models.enums.NoticiaStatus;
import com.orbytum.api.models.enums.ProjetoStatus;
import com.orbytum.api.models.exceptions.NoticiaNaoEncontradaErro;
import com.orbytum.api.models.exceptions.SemPermissaoNoGrupoErro;
import com.orbytum.api.repository.CredenciaisLoginRepository;
import com.orbytum.api.repository.GrupoRepository;
import com.orbytum.api.repository.GrupoXUsuarioRepository;
import com.orbytum.api.repository.NoticiaRepository;
import com.orbytum.api.repository.ProjetoRepository;
import com.orbytum.api.repository.ProjetoXUsuarioRepository;
import com.orbytum.api.repository.RoleRepository;
import com.orbytum.api.repository.UsuarioRepository;
import com.orbytum.api.service.NoticiaService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
public class NoticiaIntegrationTest {

    @Autowired
    private NoticiaService noticiaService;

    @Autowired
    private NoticiaRepository noticiaRepository;

    @Autowired
    private GrupoRepository grupoRepository;

    @Autowired
    private GrupoXUsuarioRepository grupoXUsuarioRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private CredenciaisLoginRepository credenciaisLoginRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private ProjetoRepository projetoRepository;

    @Autowired
    private ProjetoXUsuarioRepository projetoXUsuarioRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private static final String LIDER_EMAIL = "noticia.lider@teste.com";
    private static final String PESQUISADOR_EMAIL = "noticia.pesquisador@teste.com";
    private static final String ESTRANGEIRO_EMAIL = "noticia.estrangeiro@teste.com";

    private Grupo grupo;
    private Projeto projeto;
    private Usuario lider;
    private Usuario pesquisador;
    private Role role;

    @BeforeEach
    void setUp() {
        transactionTemplate.executeWithoutResult(status -> {
            role = roleRepository.save(new Role("Membro", List.of(), false));

            lider = usuarioRepository.save(new Usuario("Líder Notícia", LIDER_EMAIL, "11966660001", "Dr"));
            credenciaisLoginRepository.save(new CredenciaisLogin(
                    lider.getEmail(), "senha123", AccessLevel.USER, lider, null));

            pesquisador = usuarioRepository.save(new Usuario("Pesquisador Notícia", PESQUISADOR_EMAIL, "11966660002", "Dr"));
            credenciaisLoginRepository.save(new CredenciaisLogin(
                    pesquisador.getEmail(), "senha123", AccessLevel.USER, pesquisador, null));

            Usuario estrangeiro = usuarioRepository.save(new Usuario("Estrangeiro Notícia", ESTRANGEIRO_EMAIL, "11966660003", "Dr"));
            credenciaisLoginRepository.save(new CredenciaisLogin(
                    estrangeiro.getEmail(), "senha123", AccessLevel.USER, estrangeiro, null));

            grupo = grupoRepository.save(new Grupo("Grupo Notícias IT", lider));
            grupoXUsuarioRepository.save(new GrupoXUsuario(grupo, lider, role, NivelMembro.LIDER, null, true));
            grupoXUsuarioRepository.save(new GrupoXUsuario(grupo, pesquisador, role, NivelMembro.PESQUISADOR, null, true));

            projeto = projetoRepository.save(new Projeto(
                    grupo, ProjetoStatus.EM_ANDAMENTO, "Projeto Notícias", "Assunto"));
            projetoXUsuarioRepository.save(new ProjetoXUsuario(projeto, pesquisador, NivelMembro.LIDER));
        });
    }

    @AfterEach
    void tearDown() {
        transactionTemplate.executeWithoutResult(status -> {
            noticiaRepository.deleteAll();
            projetoXUsuarioRepository.deleteAll();
            projetoRepository.deleteAll();
            grupoXUsuarioRepository.deleteAll();
            grupoRepository.deleteAll();
            credenciaisLoginRepository.deleteAll();
            usuarioRepository.deleteAll();
            if (role != null) {
                roleRepository.deleteById(role.getId());
            }
        });
    }

    private NoticiaResponse criarComoPesquisador(String titulo, LocalDateTime dataFim) {
        return noticiaService.criar(
                new CreateNoticiaRequest(grupo.getId(), titulo, "Conteúdo da notícia", "https://ref.com", "Tecnologia", null, dataFim, null),
                PESQUISADOR_EMAIL);
    }

    @Test
    void noticiaDePesquisadorNascePendenteENaoApareceNaListagem() {
        NoticiaResponse criada = criarComoPesquisador("Descoberta", null);

        assertEquals(NoticiaStatus.PENDENTE, criada.status());

        NoticiaPaginadaResponse listagem = noticiaService.listar(grupo.getId(), null, null, null, null, 1, 10, PESQUISADOR_EMAIL);

        assertEquals(0, listagem.totalElements());
    }

    @Test
    void noticiaAprovadaPeloLiderApareceNaListagem() {
        NoticiaResponse criada = criarComoPesquisador("Descoberta", null);

        NoticiaResponse aprovada = noticiaService.aprovar(criada.id(), LIDER_EMAIL);
        assertEquals(NoticiaStatus.APROVADA, aprovada.status());
        assertNotNull(aprovada.dataFimExibicao());

        NoticiaPaginadaResponse listagem = noticiaService.listar(grupo.getId(), null, null, null, null, 1, 10, PESQUISADOR_EMAIL);

        assertEquals(1, listagem.totalElements());
        assertEquals("Descoberta", listagem.items().get(0).titulo());
    }

    @Test
    void noticiaDoLiderDoGrupoJaNasceAprovada() {
        NoticiaResponse criada = noticiaService.criar(
                new CreateNoticiaRequest(grupo.getId(), "Aviso do líder", "Conteúdo da notícia", "https://ref.com", "Tecnologia", null, null, null),
                LIDER_EMAIL);

        assertEquals(NoticiaStatus.APROVADA, criada.status());
        assertEquals(lider.getId(), criada.aprovadorId());
        assertNotNull(criada.dataFimExibicao());

        NoticiaPaginadaResponse listagem = noticiaService.listar(grupo.getId(), null, null, null, null, 1, 10, PESQUISADOR_EMAIL);
        assertEquals(1, listagem.totalElements());
        assertEquals(0, noticiaService.listarPendentes(grupo.getId(), null, 1, 10, LIDER_EMAIL).totalElements());
    }

    @Test
    void listaPendentesRetornaSomentePendentesDoGrupo() {
        criarComoPesquisador("Pendente 1", null);
        NoticiaResponse segunda = criarComoPesquisador("Pendente 2", null);
        noticiaService.aprovar(segunda.id(), LIDER_EMAIL);

        NoticiaPaginadaResponse pendentes = noticiaService.listarPendentes(grupo.getId(), null, 1, 10, LIDER_EMAIL);

        assertEquals(1, pendentes.totalElements());
        assertEquals("Pendente 1", pendentes.items().get(0).titulo());
    }

    @Test
    void pesquisadorNaoPodeAprovar() {
        NoticiaResponse criada = criarComoPesquisador("Descoberta", null);

        assertThrows(SemPermissaoNoGrupoErro.class, () -> noticiaService.aprovar(criada.id(), PESQUISADOR_EMAIL));
    }

    @Test
    void liderDeProjetoRotuladoVeEaprovaNoticiaDoProjeto() {
        NoticiaResponse criada = noticiaService.criar(
                new CreateNoticiaRequest(grupo.getId(), "Descoberta do projeto", "Conteúdo",
                        "https://ref.com", "Tecnologia", null, null, List.of(projeto.getId())),
                PESQUISADOR_EMAIL);

        NoticiaPaginadaResponse pendentes = noticiaService.listarPendentes(
                grupo.getId(), projeto.getId(), 1, 10, PESQUISADOR_EMAIL);

        assertEquals(1, pendentes.totalElements());
        assertEquals(criada.id(), pendentes.items().get(0).id());
        assertEquals(1, pendentes.items().get(0).projetos().size());

        NoticiaResponse aprovada = noticiaService.aprovar(criada.id(), PESQUISADOR_EMAIL);

        assertEquals(NoticiaStatus.APROVADA, aprovada.status());
    }

    @Test
    void noticiaExpiradaNaoApareceNaListagem() {
        NoticiaResponse criada = criarComoPesquisador("Antiga", LocalDateTime.now().minusDays(1));
        noticiaService.aprovar(criada.id(), LIDER_EMAIL);

        NoticiaPaginadaResponse listagem = noticiaService.listar(grupo.getId(), null, null, null, null, 1, 10, LIDER_EMAIL);

        assertEquals(0, listagem.totalElements());
    }

    @Test
    void filtroPorAssuntoRetornaApenasCorrespondentes() {
        NoticiaResponse tecnologia = criarComoPesquisador("Tech", null);
        NoticiaResponse biologia = criarComoPesquisador("Bio", null);
        noticiaService.atualizar(biologia.id(),
                new com.orbytum.api.models.dto.request.EditNoticiaRequest(
                        biologia.titulo(), biologia.conteudo(), biologia.referencia(), "Biologia", null, null, null),
                PESQUISADOR_EMAIL);
        noticiaService.aprovar(tecnologia.id(), LIDER_EMAIL);
        noticiaService.aprovar(biologia.id(), LIDER_EMAIL);

        NoticiaPaginadaResponse listagem = noticiaService.listar(grupo.getId(), null, "Tecnologia", null, null, 1, 10, LIDER_EMAIL);

        assertEquals(1, listagem.totalElements());
        assertEquals("Tech", listagem.items().get(0).titulo());
    }

    @Test
    void membroDeOutroGrupoNaoConsultaNoticias() {
        criarComoPesquisador("Descoberta", null);

        assertThrows(RuntimeException.class,
                () -> noticiaService.listar(grupo.getId(), null, null, null, null, 1, 10, ESTRANGEIRO_EMAIL));
    }

    // ---------------------------------------------------------------- REQ-093: visibilidade por projeto

    @Test
    void noticiaDeProjetoSoApareceParaParticipantesEGestores() {
        String outroEmail = "noticia.outro@teste.com";
        transactionTemplate.executeWithoutResult(status -> {
            Usuario outro = usuarioRepository.save(new Usuario("Outro Pesquisador", outroEmail, "11966660004", "Ms"));
            credenciaisLoginRepository.save(new CredenciaisLogin(outro.getEmail(), "senha123", AccessLevel.USER, outro, null));
            grupoXUsuarioRepository.save(new GrupoXUsuario(grupo, outro, role, NivelMembro.PESQUISADOR, null, true));
        });

        NoticiaResponse publica = noticiaService.criar(new CreateNoticiaRequest(grupo.getId(), "Notícia aberta",
                "Conteúdo", "https://ref.com", "Tecnologia", null, null, null), LIDER_EMAIL);
        NoticiaResponse restrita = noticiaService.criar(new CreateNoticiaRequest(grupo.getId(), "Notícia do projeto",
                "Conteúdo", "https://ref.com", "Tecnologia", null, null, List.of(projeto.getId())), LIDER_EMAIL);
        for (NoticiaResponse n : List.of(publica, restrita)) {
            if (n.status() != NoticiaStatus.APROVADA) {
                noticiaService.aprovar(n.id(), LIDER_EMAIL);
            }
        }

        NoticiaPaginadaResponse doOutro = noticiaService.listar(grupo.getId(), null, null, null, null, 1, 10, outroEmail);
        NoticiaPaginadaResponse doParticipante = noticiaService.listar(grupo.getId(), null, null, null, null, 1, 10, PESQUISADOR_EMAIL);
        NoticiaPaginadaResponse doLiderDoGrupo = noticiaService.listar(grupo.getId(), null, null, null, null, 1, 10, LIDER_EMAIL);

        assertEquals(1, doOutro.totalElements());
        assertEquals("Notícia aberta", doOutro.items().get(0).titulo());
        assertEquals(2, doParticipante.totalElements());
        assertEquals(2, doLiderDoGrupo.totalElements());
        assertThrows(NoticiaNaoEncontradaErro.class, () -> noticiaService.buscar(restrita.id(), outroEmail));
        assertEquals(restrita.id(), noticiaService.buscar(restrita.id(), PESQUISADOR_EMAIL).id());
    }
}
