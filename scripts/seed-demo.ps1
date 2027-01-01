<#
.SYNOPSIS
  Seeds a fictional demo company ("Construtora Exemplo") through the public API,
  then back-dates the opportunities with one SQL script so the "money at risk"
  screens have a story to show.

.DESCRIPTION
  - Everything is created through the API, so audit log, outbox and validation
    behave exactly as in real use.
  - The API always stamps "now", so a single UPDATE afterwards sets
    created_at / status_changed_at / last_activity_at / next_step_at.
  - Local use only: refuses to run against a non-localhost URL unless -AllowRemote.
  - The owner password is read from a prompt and never written to disk.
    Seller passwords are random and discarded (reset them if you ever need one).

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\scripts\seed-demo.ps1

.EXAMPLE
  .\scripts\seed-demo.ps1 -OwnerEmail demo2@demo.invalid -DbUser fluxopro -DbName fluxopro
#>
[CmdletBinding()]
param(
    [string]$Base = "http://localhost:8082",
    [string]$OwnerEmail = "demo@demo.invalid",
    [string]$ComposeFile = "docker-compose.yml",
    [string]$DbService = "db",
    [string]$DbUser = "fluxopro",
    [string]$DbName = "fluxopro",
    [switch]$AllowRemote
)

$ErrorActionPreference = "Stop"

if (-not $AllowRemote -and $Base -notmatch '^https?://(localhost|127\.0\.0\.1)(:\d+)?') {
    throw "Refusing to seed '$Base'. This script is meant for a local environment. Use -AllowRemote only if you are sure."
}

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Path,
        $Body = $null,
        [string]$Token = $null
    )
    $headers = @{}
    if ($Token) { $headers["Authorization"] = "Bearer $Token" }
    $req = @{ Method = $Method; Uri = "$Base$Path"; Headers = $headers }
    if ($null -ne $Body) {
        $json = $Body | ConvertTo-Json -Depth 5 -Compress
        $req["Body"] = [System.Text.Encoding]::UTF8.GetBytes($json)
        $req["ContentType"] = "application/json; charset=utf-8"
    }
    try {
        Invoke-RestMethod @req
    }
    catch {
        $detail = ""
        if ($_.ErrorDetails -and $_.ErrorDetails.Message) { $detail = $_.ErrorDetails.Message }
        throw "API $Method $Path failed: $($_.Exception.Message) $detail"
    }
}

# ---------------------------------------------------------------- owner account
$secure = Read-Host "Password for the demo owner ($OwnerEmail), at least 8 characters" -AsSecureString
$ownerPassword = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
    [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
if ($ownerPassword.Length -lt 8) { throw "The password must have at least 8 characters." }

Write-Host "Creating company and owner..."
$reg = Invoke-Api POST "/auth/register" @{
    companyName = "Construtora Exemplo"
    name        = "Marina Duarte"
    email       = $OwnerEmail
    password    = $ownerPassword
}
$token = $reg.accessToken
if (-not $token) { throw "Register did not return an accessToken: $($reg | ConvertTo-Json -Compress)" }

$me = Invoke-Api GET "/me" -Token $token
$userIds = @($me.userId)   # index 0 = owner

# --------------------------------------------------------------------- sellers
Write-Host "Creating sellers..."
$domain = $OwnerEmail.Split("@")[1]
$sellerDefs = @(
    @{ name = "Rafael Lima";  email = "rafael.lima@$domain" }
    @{ name = "Bruno Castro"; email = "bruno.castro@$domain" }
)
foreach ($s in $sellerDefs) {
    $pw = ([guid]::NewGuid().ToString("N")).Substring(0, 16) + "aA1"
    Invoke-Api POST "/users" @{ name = $s.name; email = $s.email; password = $pw } $token | Out-Null
}
$users = @(Invoke-Api GET "/users" -Token $token)
foreach ($s in $sellerDefs) {
    $match = $users | Where-Object { $_.email -eq $s.email }
    if (-not $match) { throw "Seller $($s.email) not found after creation." }
    $userIds += $match.id   # index 1 = Rafael, 2 = Bruno
}

# ------------------------------------------------------------------- customers
Write-Host "Creating customers..."
$customerDefs = @(
    @{ key = "vila-verde";  name = "Condomínio Vila Verde";       phone = "(61) 90000-0001" }
    @{ key = "helena";      name = "Arq. Helena Prado";           phone = "(61) 90000-0002" }
    @{ key = "pao-dourado"; name = "Padaria Pão Dourado";         phone = "(61) 90000-0003" }
    @{ key = "sorriso";     name = "Clínica Sorriso";             phone = "(61) 90000-0004" }
    @{ key = "nova-era";    name = "Incorporadora Nova Era";      phone = "(61) 90000-0005" }
    @{ key = "pequeno";     name = "Escola Pequeno Mundo";        phone = "(61) 90000-0006" }
    @{ key = "albuquerque"; name = "Família Albuquerque";         phone = "(61) 90000-0007" }
    @{ key = "rota40";      name = "Oficina Rota 40";             phone = "(61) 90000-0008" }
    @{ key = "brisa";       name = "Hotel Brisa do Lago";         phone = "(61) 90000-0009" }
    @{ key = "biovida";     name = "Laboratório Bio Vida";        phone = "(61) 90000-0010" }
)
$customerIds = @{}
foreach ($c in $customerDefs) {
    $created = Invoke-Api POST "/customers" @{ name = $c.name; phone = $c.phone } $token
    if (-not $created.id) { throw "Unexpected response creating customer: $($created | ConvertTo-Json -Compress)" }
    $customerIds[$c.key] = $created.id
}

# ---------------------------------------------------------------- opportunities
# owner:        0 = Marina (owner), 1 = Rafael, 2 = Bruno
# statusDays:   days since the last status change
# activityDays: days since the last activity
# nextStep:     days from today (negative = overdue), or $null for "no next step"
$opps = @(
    # Stalled: no activity for a long time
    @{ customer = "nova-era";    title = "Projeto estrutural - Torre B";        amount = 120000; status = "NEGOTIATION";   owner = 0; statusDays = 24; activityDays = 22; nextStep = $null; note = $null }
    @{ customer = "sorriso";     title = "Laudo técnico e adequação";           amount = 18500;  status = "PROPOSAL";      owner = 1; statusDays = 18; activityDays = 16; nextStep = $null; note = $null }
    @{ customer = "vila-verde";  title = "Reforma da cobertura";                amount = 48000;  status = "PROPOSAL";      owner = 2; statusDays = 21; activityDays = 19; nextStep = $null; note = $null }
    @{ customer = "pequeno";     title = "Ampliação do refeitório";             amount = 36000;  status = "QUALIFICATION"; owner = 1; statusDays = 17; activityDays = 15; nextStep = $null; note = $null }

    # Overdue: recent activity, but the next step date has passed
    @{ customer = "brisa";       title = "Projeto elétrico e SPDA";             amount = 64000;  status = "NEGOTIATION";   owner = 0; statusDays = 6;  activityDays = 3; nextStep = -2; note = "Cobrar retorno sobre a proposta" }
    @{ customer = "rota40";      title = "Regularização e as-built";            amount = 9800;   status = "PROPOSAL";      owner = 2; statusDays = 5;  activityDays = 4; nextStep = -1; note = "Reenviar proposta revisada" }
    @{ customer = "albuquerque"; title = "Reforma de fachada";                  amount = 27500;  status = "QUALIFICATION"; owner = 1; statusDays = 7;  activityDays = 5; nextStep = -3; note = "Agendar visita técnica" }

    # No next step: recent activity, but nothing scheduled
    @{ customer = "helena";      title = "Projeto de interiores";               amount = 21000;  status = "LEAD";          owner = 2; statusDays = 1;  activityDays = 1; nextStep = $null; note = $null }
    @{ customer = "biovida";     title = "Laudo de vistoria cautelar";          amount = 7500;   status = "LEAD";          owner = 0; statusDays = 2;  activityDays = 2; nextStep = $null; note = $null }
    @{ customer = "nova-era";    title = "Galpão logístico - levantamento";     amount = 89000;  status = "QUALIFICATION"; owner = 1; statusDays = 3;  activityDays = 2; nextStep = $null; note = $null }

    # Healthy: recent activity and a next step scheduled
    @{ customer = "sorriso";     title = "Reforma do consultório";              amount = 32000;  status = "NEGOTIATION";   owner = 0; statusDays = 4;  activityDays = 1; nextStep = 2; note = "Fechar cronograma com o cliente" }
    @{ customer = "vila-verde";  title = "Acompanhamento de obra - Bloco A";    amount = 15000;  status = "PROPOSAL";      owner = 2; statusDays = 3;  activityDays = 1; nextStep = 0; note = "Ligar para confirmar proposta" }

    # Closed
    @{ customer = "pao-dourado"; title = "Projeto hidrossanitário";             amount = 14200;  status = "WON";           owner = 1; statusDays = 6;  activityDays = 6; nextStep = $null; note = $null }
    @{ customer = "pequeno";     title = "Consultoria de acessibilidade";       amount = 11000;  status = "WON";           owner = 0; statusDays = 12; activityDays = 12; nextStep = $null; note = $null }
    @{ customer = "albuquerque"; title = "Pergolado e paisagismo";              amount = 5000;   status = "LOST";          owner = 2; statusDays = 9;  activityDays = 9; nextStep = $null; note = $null; lostReason = "Escolheu outro fornecedor" }
)

$statusPath = @{
    LEAD          = @()
    QUALIFICATION = @("QUALIFICATION")
    PROPOSAL      = @("QUALIFICATION", "PROPOSAL")
    NEGOTIATION   = @("QUALIFICATION", "PROPOSAL", "NEGOTIATION")
    WON           = @("QUALIFICATION", "PROPOSAL", "NEGOTIATION", "WON")
    LOST          = @("QUALIFICATION", "LOST")
}

Write-Host "Creating opportunities..."
foreach ($o in $opps) {
    $created = Invoke-Api POST "/opportunities" @{
        customerId = $customerIds[$o.customer]
        title      = $o.title
        amount     = $o.amount
    } $token
    $id = $created.id
    if (-not $id) { throw "Unexpected response creating opportunity: $($created | ConvertTo-Json -Compress)" }
    $o["id"] = $id

    # Reassign while the opportunity is still open.
    if ($o.owner -ne 0) {
        $v = (Invoke-Api GET "/opportunities/$id" -Token $token).version
        Invoke-Api PATCH "/opportunities/$id/owner" @{ ownerId = $userIds[$o.owner]; version = $v } $token | Out-Null
    }

    # Move through the funnel one step at a time, re-reading the version each time.
    foreach ($step in $statusPath[$o.status]) {
        $v = (Invoke-Api GET "/opportunities/$id" -Token $token).version
        $body = @{ status = $step; lostReason = $null; version = $v }
        if ($step -eq "LOST") { $body.lostReason = $o.lostReason }
        Invoke-Api PATCH "/opportunities/$id/status" $body $token | Out-Null
    }
}

# ----------------------------------------------------------- back-date with SQL
Write-Host "Back-dating opportunities..."
$sql = New-Object System.Text.StringBuilder
foreach ($o in $opps) {
    $createdDays = [Math]::Max($o.statusDays, $o.activityDays) + 7
    $next = "NULL"
    $noteSql = "NULL"
    if ($null -ne $o.nextStep) {
        $next = "((now() AT TIME ZONE 'America/Sao_Paulo')::date + ($($o.nextStep)))"
        $noteSql = "'" + $o.note.Replace("'", "''") + "'"
    }
    [void]$sql.AppendLine("UPDATE opportunity SET created_at = now() - interval '$createdDays days', status_changed_at = now() - interval '$($o.statusDays) days', last_activity_at = now() - interval '$($o.activityDays) days', next_step_at = $next, next_step_note = $noteSql WHERE id = '$($o.id)';")
}
$sqlText = $sql.ToString()

$tmp = Join-Path $env:TEMP "seed-demo-dates.sql"
[System.IO.File]::WriteAllText($tmp, $sqlText, (New-Object System.Text.UTF8Encoding($false)))

$OutputEncoding = New-Object System.Text.UTF8Encoding($false)
$sqlText | docker compose -f $ComposeFile exec -T $DbService psql -U $DbUser -d $DbName -v ON_ERROR_STOP=1
if ($LASTEXITCODE -ne 0) {
    Write-Warning "Could not run the SQL automatically. The opportunities exist, but their dates are still 'now'."
    Write-Warning "Run it manually: Get-Content '$tmp' | docker compose -f $ComposeFile exec -T $DbService psql -U $DbUser -d $DbName"
    exit 1
}

# --------------------------------------------------------------------- summary
Write-Host ""
Write-Host "Done. Log in as: $OwnerEmail"
Write-Host "Money at risk now:"
Invoke-Api GET "/money/at-risk" -Token $token | ConvertTo-Json -Depth 4
