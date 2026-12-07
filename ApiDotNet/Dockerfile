FROM mcr.microsoft.com/dotnet/sdk:10.0 AS build
WORKDIR /src
COPY ["ApiDotNet/BackendApi.csproj", "ApiDotNet/"]
RUN dotnet restore "ApiDotNet/BackendApi.csproj"
COPY ["ApiDotNet/", "ApiDotNet/"]
COPY ["Banco/01_schema.sql", "Banco/01_schema.sql"]
COPY ["Banco/03_adequacao_diagramas.sql", "Banco/03_adequacao_diagramas.sql"]
COPY ["Banco/04_sincronizacao.sql", "Banco/04_sincronizacao.sql"]
RUN dotnet publish "ApiDotNet/BackendApi.csproj" --no-restore -c Release -o /out

FROM mcr.microsoft.com/dotnet/aspnet:10.0
WORKDIR /app
COPY --from=build /out/ ./
# Pasta das chaves de DataProtection (volume no compose) já com o dono certo.
RUN mkdir -p /home/app/.aspnet/DataProtection-Keys && chown -R $APP_UID:$APP_UID /home/app/.aspnet
USER $APP_UID
EXPOSE 8080
ENTRYPOINT ["dotnet", "BackendApi.dll"]
