using System.Globalization;
using System.Text;
using BackendApi.DTOs;

namespace BackendApi.Services;

// Relatório de uma página, com conteúdo restrito a rótulos e números do servidor.
internal static class RelatorioPdf
{
    public static byte[] Gerar(RelatorioDTO r, DateOnly de, DateOnly ate)
    {
        var linhas = new[]
        {
            "Luminous Wallet - Relatorio financeiro",
            FormattableString.Invariant($"Periodo: {de:yyyy-MM-dd} a {ate:yyyy-MM-dd} | Criterio: {r.Criterio}"),
            "Valores em centavos de real",
            $"Receitas: {r.ReceitasCentavos}",
            $"Despesas: {r.DespesasCentavos}",
            $"Taxas: {r.TaxasCentavos}",
            $"Ajustes: {r.AjustesCentavos}",
            $"Reembolsos recebidos: {r.ReembolsosRecebidosCentavos}",
            $"Reembolsos pagos: {r.ReembolsosPagosCentavos}",
            $"Principal de faturas: {r.PrincipalFaturasCentavos}",
            $"Encargos de cartao: {r.EncargosCartaoCentavos}"
        };

        var conteudo = new StringBuilder("BT /F1 12 Tf 18 TL 48 790 Td\n");
        foreach (var linha in linhas)
        {
            var segura = linha.Replace("\\", "\\\\").Replace("(", "\\(").Replace(")", "\\)");
            conteudo.Append('(').Append(segura).AppendLine(") Tj T*");
        }
        conteudo.Append("ET\n");

        string[] objetos =
        [
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
            $"<< /Length {Encoding.ASCII.GetByteCount(conteudo.ToString())} >>\nstream\n{conteudo}endstream"
        ];
        using var pdf = new MemoryStream();
        void Escrever(string texto) => pdf.Write(Encoding.ASCII.GetBytes(texto));
        Escrever("%PDF-1.4\n");
        var posicoes = new List<long>();
        for (var i = 0; i < objetos.Length; i++)
        {
            posicoes.Add(pdf.Position);
            Escrever($"{i + 1} 0 obj\n{objetos[i]}\nendobj\n");
        }
        var xref = pdf.Position;
        Escrever($"xref\n0 {objetos.Length + 1}\n0000000000 65535 f \n");
        foreach (var posicao in posicoes)
            Escrever(posicao.ToString("D10", CultureInfo.InvariantCulture) + " 00000 n \n");
        Escrever($"trailer\n<< /Size {objetos.Length + 1} /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n");
        return pdf.ToArray();
    }
}
