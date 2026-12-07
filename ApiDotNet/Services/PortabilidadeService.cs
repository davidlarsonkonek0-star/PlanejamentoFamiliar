using System.Globalization;
using System.Security.Cryptography;
using System.Text;
using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Repositories;
using Microsoft.VisualBasic.FileIO;

namespace BackendApi.Services;

public sealed record ImportarCsvDTO(Guid ContaId, string Csv);
public sealed record RestaurarBackupDTO(Guid ContaId, string Backup, string Senha);
public sealed record CriarBackupDTO(Guid ContaId, string Senha);

public sealed class PortabilidadeService(BancoDados banco, CarteiraRepository repositorio,
    CarteiraService carteira, ComandoService comandos)
{
    private const string Cabecalho = "natureza,valorCentavos,competencia,efetivacao,observacao,motivo";
    private const int MaximoLinhas = 1000;
    private static readonly byte[] VersaoBackup = "LUM1"u8.ToArray();

    public async Task<string> ExportarCsvAsync(Guid usuario, Guid contaId, CancellationToken ct, bool paraPlanilha = true)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        _ = await repositorio.BuscarContaAsync(con, null, "PESSOAL", usuario, contaId, ct)
            ?? throw ErroApi.NaoEncontrado("Conta pessoal não encontrada.");
        var movimentos = await repositorio.ListarLancamentosPeriodoAsync(con, null, "PESSOAL", usuario, ct);
        var linhas = movimentos.Where(l => l.ContaId == contaId && !l.Excluido && l.VinculoOperacaoId is null
            && l.Natureza is ("RECEITA" or "DESPESA" or "AJUSTE")).Take(MaximoLinhas + 1).ToArray();
        if (linhas.Length > MaximoLinhas)
            throw ErroApi.Validacao("contaId", $"A exportação suporta até {MaximoLinhas} lançamentos.");
        var csv = new StringBuilder().AppendLine(Cabecalho);
        foreach (var l in linhas)
        {
            csv.AppendLine(string.Join(',',
                l.Natureza, RegrasFinanceiras.FormatarCentavos(l.ValorCentavos),
                l.Competencia.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture),
                l.Efetivacao?.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture),
                CampoCsv(l.Observacao, paraPlanilha), CampoCsv(l.Motivo, paraPlanilha)));
        }
        var resultado = csv.ToString();
        if (Encoding.UTF8.GetByteCount(resultado) > 1_300_000)
            throw ErroApi.Validacao("contaId", "Os lançamentos excedem o limite de exportação de 1,3 MB.");
        return resultado;
    }

    public Task<ResultadoComandoDTO<object>> ImportarAsync(Guid usuario, Guid chave, Guid contaId, string csv, CancellationToken ct, bool dePlanilha = true)
    {
        var linhas = LerCsv(contaId, csv, dePlanilha);
        return comandos.ExecutarAsync<object>(usuario, $"pessoal:{usuario}", chave, "lancamentos.importados",
            new { contaId, linhas }, async (con, tx) =>
            {
                await carteira.ExigirContaAtivaAsync(con, tx, "PESSOAL", usuario, contaId, ct);
                foreach (var linha in linhas)
                    await carteira.RegistrarLancamentoAsync(con, tx, usuario, null, linha, ct);
                return (new { contaId, quantidade = linhas.Count }, 1L);
            }, ct);
    }

    public async Task<string> CriarBackupAsync(Guid usuario, CriarBackupDTO dto, CancellationToken ct)
    {
        ValidarSenha(dto.Senha);
        var texto = Encoding.UTF8.GetBytes(await ExportarCsvAsync(usuario, dto.ContaId, ct, paraPlanilha: false));
        var sal = RandomNumberGenerator.GetBytes(16);
        var nonce = RandomNumberGenerator.GetBytes(12);
        var tag = new byte[16];
        var cifrado = new byte[texto.Length];
        var chave = DerivarChave(dto.Senha, sal);
        try
        {
            using var aes = new AesGcm(chave, tag.Length);
            aes.Encrypt(nonce, texto, cifrado, tag, VersaoBackup);
            return Convert.ToBase64String([.. VersaoBackup, .. sal, .. nonce, .. tag, .. cifrado]);
        }
        finally
        {
            CryptographicOperations.ZeroMemory(chave);
            CryptographicOperations.ZeroMemory(texto);
        }
    }

    public Task<ResultadoComandoDTO<object>> RestaurarAsync(Guid usuario, Guid chaveOperacao, RestaurarBackupDTO dto, CancellationToken ct)
    {
        ValidarSenha(dto.Senha);
        if (dto.Backup is null || dto.Backup.Length > 2_000_000)
            throw ErroApi.Validacao("backup", "Informe um backup de até 2 milhões de caracteres.");
        byte[] binario;
        try { binario = Convert.FromBase64String(dto.Backup); }
        catch (FormatException) { throw ErroApi.Validacao("backup", "Arquivo de backup inválido."); }
        if (binario.Length < 48 || !binario.AsSpan(0, 4).SequenceEqual(VersaoBackup))
            throw ErroApi.Validacao("backup", "Versão do backup inválida.");

        var texto = new byte[binario.Length - 48];
        var chave = DerivarChave(dto.Senha, binario.AsSpan(4, 16));
        try
        {
            using var aes = new AesGcm(chave, 16);
            aes.Decrypt(binario.AsSpan(20, 12), binario.AsSpan(48), binario.AsSpan(32, 16), texto, VersaoBackup);
            return ImportarAsync(usuario, chaveOperacao, dto.ContaId, Encoding.UTF8.GetString(texto), ct, dePlanilha: false);
        }
        catch (CryptographicException)
        {
            throw ErroApi.Validacao("backup", "Backup corrompido ou senha incorreta.");
        }
        finally
        {
            CryptographicOperations.ZeroMemory(chave);
            CryptographicOperations.ZeroMemory(texto);
        }
    }

    private static byte[] DerivarChave(string senha, ReadOnlySpan<byte> sal) =>
        Rfc2898DeriveBytes.Pbkdf2(senha, sal, 600_000, HashAlgorithmName.SHA256, 32);

    private static void ValidarSenha(string? senha)
    {
        if (senha is null || senha.Length is < 12 or > 128)
            throw ErroApi.Validacao("senha", "Informe uma senha de backup entre 12 e 128 caracteres.");
    }

    private static List<CriarLancamentoDTO> LerCsv(Guid contaId, string csv, bool dePlanilha)
    {
        if (string.IsNullOrEmpty(csv) || Encoding.UTF8.GetByteCount(csv) > 1_400_000)
            throw ErroApi.Validacao("csv", "Informe um CSV de até 1,4 MB.");
        using var parser = new TextFieldParser(new StringReader(csv.TrimStart('\uFEFF')))
        {
            HasFieldsEnclosedInQuotes = true,
            TrimWhiteSpace = false,
        };
        parser.SetDelimiters(",");
        var linhas = new List<CriarLancamentoDTO>();
        try
        {
            if (string.Join(',', parser.ReadFields() ?? []) != Cabecalho)
                throw ErroApi.Validacao("csv", "O cabeçalho deve ser " + Cabecalho);
            while (!parser.EndOfData)
            {
                var c = parser.ReadFields();
                if (c is null || c.Length != 6 || linhas.Count == MaximoLinhas ||
                    !DateOnly.TryParseExact(c[2], "yyyy-MM-dd", CultureInfo.InvariantCulture, DateTimeStyles.None, out var competencia))
                    throw ErroApi.Validacao("csv", $"Linha de dados {linhas.Count + 1} inválida ou limite excedido.");
                DateOnly? efetivacao = null;
                if (c[3].Length > 0)
                {
                    if (!DateOnly.TryParseExact(c[3], "yyyy-MM-dd", CultureInfo.InvariantCulture, DateTimeStyles.None, out var data))
                        throw ErroApi.Validacao("csv", $"Data de efetivação inválida na linha {linhas.Count + 1}.");
                    efetivacao = data;
                }
                linhas.Add(new(contaId, c[0], c[1], competencia, efetivacao, null, LerCampoCsv(c[4], dePlanilha), LerCampoCsv(c[5], dePlanilha), null));
            }
        }
        catch (MalformedLineException)
        {
            throw ErroApi.Validacao("csv", $"Estrutura CSV inválida na linha {parser.ErrorLineNumber}.");
        }
        return linhas;
    }

    // O prefixo mantém campos livres inertes em planilhas. A importação remove somente o escape criado aqui.
    private static string CampoCsv(string? valor, bool paraPlanilha)
    {
        valor ??= "";
        if (paraPlanilha && ExigeEscape(valor)) valor = "'" + valor;
        return "\"" + valor.Replace("\"", "\"\"") + "\"";
    }

    private static string LerCampoCsv(string valor, bool dePlanilha) =>
        dePlanilha && valor.StartsWith('\'') && ExigeEscape(valor[1..]) ? valor[1..] : valor;

    private static bool ExigeEscape(string valor)
    {
        var limpo = valor.TrimStart();
        return valor.StartsWith('\t') || valor.StartsWith('\r') || valor.StartsWith('\n')
            || (limpo.Length > 0 && "=+-@'".Contains(limpo[0]));
    }
}
