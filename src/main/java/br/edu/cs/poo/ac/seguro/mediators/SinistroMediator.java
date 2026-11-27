package br.edu.cs.poo.ac.seguro.mediators;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import br.edu.cs.poo.ac.seguro.daos.*;
import br.edu.cs.poo.ac.seguro.entidades.*;
import br.edu.cs.poo.ac.seguro.excecoes.ExcecaoValidacaoDados;

public class SinistroMediator {
    private static final SinistroMediator INSTANCIA = new SinistroMediator();
    private VeiculoDAO daoVeiculo = new VeiculoDAO();
    private ApoliceDAO daoApolice = new ApoliceDAO();
    private SinistroDAO daoSinistro = new SinistroDAO();
    private SinistroMediator() {}
    public static SinistroMediator getInstancia() { return INSTANCIA; }

    public String incluirSinistro(DadosSinistro dados, LocalDateTime dataHoraAtual) throws ExcecaoValidacaoDados {
        List<String> erros = new ArrayList<>();
        if (dados == null) {
            erros.add("Dados do sinistro devem ser informados");
            throw new ExcecaoValidacaoDados(erros);
        }
        if (dados.getDataHoraSinistro() == null) {
            erros.add("Data/hora do sinistro deve ser informada");
        } else if (dataHoraAtual == null || !dados.getDataHoraSinistro().isBefore(dataHoraAtual)) {
            erros.add("Data/hora do sinistro deve ser menor que a data/hora atual");
        }
        Veiculo veiculo = null;
        if (StringUtils.ehNuloOuBranco(dados.getPlaca())) {
            erros.add("Placa do Veículo deve ser informada");
        } else {
            veiculo = daoVeiculo.buscar(dados.getPlaca());
            if (veiculo == null) erros.add("Veículo não cadastrado");
        }
        if (StringUtils.ehNuloOuBranco(dados.getUsuarioRegistro())) erros.add("Usuário do registro de sinistro deve ser informado");
        if (dados.getValorSinistro() <= 0) erros.add("Valor do sinistro deve ser maior que zero");
        TipoSinistro tipo = TipoSinistro.getTipoSinistro(dados.getCodigoTipoSinistro());
        if (tipo == null) erros.add("Código do tipo de sinistro inválido");
        if (!erros.isEmpty()) throw new ExcecaoValidacaoDados(erros);

        Apolice apolice = null;
        LocalDate data = dados.getDataHoraSinistro().toLocalDate();
        for (Registro registro : daoApolice.buscarTodos()) {
            Apolice candidata = (Apolice) registro;
            LocalDate inicio = candidata.getDataInicioVigencia();
            if (candidata.getVeiculo() != null && Objects.equals(candidata.getVeiculo().getPlaca(), dados.getPlaca())
                    && inicio != null && !data.isBefore(inicio) && data.isBefore(inicio.plusYears(1))) {
                apolice = candidata; break;
            }
        }
        if (apolice == null) {
            erros.add("Não existe apólice vigente para o veículo");
            throw new ExcecaoValidacaoDados(erros);
        }
        BigDecimal valor = new BigDecimal(dados.getValorSinistro());
        if (valor.compareTo(apolice.getValorMaximoSegurado()) > 0) {
            erros.add("Valor do sinistro não pode ultrapassar o valor máximo segurado constante na apólice");
            throw new ExcecaoValidacaoDados(erros);
        }
        List<Sinistro> anteriores = new ArrayList<>();
        for (Registro registro : daoSinistro.buscarTodos()) {
            Sinistro sinistro = (Sinistro) registro;
            if (Objects.equals(apolice.getNumero(), sinistro.getNumeroApolice())) anteriores.add(sinistro);
        }
        Collections.sort(anteriores, new ComparadorSinistroSequencial());
        int sequencial = anteriores.isEmpty() ? 1 : anteriores.get(anteriores.size() - 1).getSequencial() + 1;
        String numero = "S" + apolice.getNumero() + String.format("%03d", sequencial);
        Sinistro sinistro = new Sinistro(numero, veiculo, dados.getDataHoraSinistro(), dataHoraAtual,
                dados.getUsuarioRegistro(), valor, tipo);
        sinistro.setNumeroApolice(apolice.getNumero());
        sinistro.setSequencial(sequencial);
        if (!daoSinistro.incluir(sinistro)) {
            erros.add("Não foi possível incluir o sinistro");
            throw new ExcecaoValidacaoDados(erros);
        }
        return numero;
    }
}
