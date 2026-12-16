param([string]$BaseUrl="http://localhost:3000", [string]$Email="myhospital@mp.gov.in", [string]$Password="pass123")
$ErrorActionPreference = "Stop"
Write-Host "Health..."; Invoke-RestMethod "$BaseUrl/actuator/health" | Out-Null
$login = Invoke-RestMethod -Method Post -Uri "$BaseUrl/auth/login" -ContentType 'application/json' -Body (@{email=$Email;password=$Password}|ConvertTo-Json)
$headers=@{Authorization="Bearer $($login.token)"}
$patients=Invoke-RestMethod "$BaseUrl/patients" -Headers $headers
$doctors=Invoke-RestMethod "$BaseUrl/doctors" -Headers $headers
$schedules=Invoke-RestMethod "$BaseUrl/appointments/schedules" -Headers $headers
$wards=Invoke-RestMethod "$BaseUrl/wards" -Headers $headers
$beds=Invoke-RestMethod "$BaseUrl/wards/beds" -Headers $headers
Write-Host "Patients: $($patients.Count)"; Write-Host "Doctors: $($doctors.Count)"; Write-Host "Schedules: $($schedules.Count)"; Write-Host "Wards: $($wards.Count)"; Write-Host "Beds: $($beds.Count)"
if($patients.Count -lt 1 -or $doctors.Count -lt 1 -or $schedules.Count -lt 1 -or $beds.Count -lt 1){ throw "Demo HMS data is incomplete" }
Write-Host "MedSutra HMS smoke test passed."
