using System.Net;
using System.Net.Sockets;
using System.Text.Json;
using PhoneBox.Agent;
using Xunit;

/// <summary>InstallerPort (#682): what setup learns from --write-port and what --save-port writes, on settings in a temporary folder.</summary>
public sealed class InstallerPortTests : IDisposable
{
    private readonly string _dir = Path.Combine(Path.GetTempPath(), $"phonebox-installerport-{Guid.NewGuid():N}");

    public InstallerPortTests() => Directory.CreateDirectory(_dir);
    public void Dispose() => Directory.Delete(_dir, true);

    private string Config => Path.Combine(_dir, "config.json");
    private string Output => Path.Combine(_dir, "port");

    private static Func<int, string?> Taken(params int[] ports) => p => ports.Contains(p) ? "in-use" : null;

    private Dictionary<string, string> Read() =>
        File.ReadAllLines(Output).Select(l => l.Split('=', 2)).ToDictionary(p => p[0], p => p[1]);

    [Fact]
    public void AFreeSavedPortIsAllSetupNeeds()
    {
        Assert.Equal(new[] { "saved=18585", "port=18585" }, InstallerPort.Describe(18585, 18585, 8766, Taken(), _ => null));
        Assert.Equal(new[] { "saved=8585", "port=18585" }, InstallerPort.Describe(8585, 18585, 8766, Taken(), _ => null));
    }

    [Fact]
    public void ATakenPortNamesItsProgramAndOffersTheNextFreeOneButNeverTheWifiPort()
    {
        var lines = InstallerPort.Describe(8585, 8585, 8766, Taken(8585, 8767), p => p == 8585 ? "Code (PID 23788)" : null);
        Assert.Equal(new[] { "saved=8585", "port=8585", "problem=in-use", "program=Code (PID 23788)", "free=8768" }, lines);
    }

    [Fact]
    public void TheWifiPortIsAProblemOfItsOwn()
    {
        var lines = InstallerPort.Describe(8585, 8766, 8766, Taken(), _ => "never asked");
        Assert.Equal(new[] { "saved=8585", "port=8766", "problem=wifi", "free=8767" }, lines);
    }

    [Fact]
    public void AReservedPortWithNoProgramAndNoFreePortSaySoOnly()
    {
        var lines = InstallerPort.Describe(8585, 8585, 8766, p => "reserved", _ => null);
        Assert.Equal(new[] { "saved=8585", "port=8585", "problem=reserved" }, lines);
    }

    [Fact]
    public void WritePortDescribesTheSavedPortOrTheWantedOne()
    {
        // the saved port held by a listener here: the agent could not open it
        using var listener = new TcpListener(IPAddress.Loopback, 0);
        listener.Start();
        var taken = ((IPEndPoint)listener.LocalEndpoint).Port;
        File.WriteAllText(Config, $$"""{ "port": {{taken}}, "lan": { "port": 8766 } }""");

        Assert.Null(InstallerPort.Run(["--print-install-dir", "--write-port", Output], Config, defaultConfig: false));
        var saved = Read();
        Assert.Equal(taken.ToString(), saved["saved"]);
        Assert.Equal(taken.ToString(), saved["port"]);
        Assert.Equal("in-use", saved["problem"]);
        Assert.True(int.Parse(saved["free"]) > 8766);

        File.Delete(Output);
        Assert.Null(InstallerPort.Run(["--print-install-dir", "--write-port", Output, "--wanted-port", "8766"], Config, defaultConfig: false));
        Assert.Equal("wifi", Read()["problem"]);
    }

    [Theory]
    [InlineData("80")]
    [InlineData("65536")]
    [InlineData("6000")]
    [InlineData("port")]
    [InlineData("+18585")]
    public void AWantedPortOutsideTheRangeIsRefused(string port)
    {
        Assert.NotNull(InstallerPort.Run(["--print-install-dir", "--write-port", Output, "--wanted-port", port], Config, defaultConfig: false));
        Assert.False(File.Exists(Output));
    }

    [Fact]
    public void SavePortKeepsTheRestOfTheSettings()
    {
        File.WriteAllText(Config, """
            {
              // as in config.default.json
              "Port": 8585,
              "deviceSerial": "fixture-phone",
              "lan": { "port": 8790 },
            }
            """);
        Assert.Null(InstallerPort.Run(["--print-install-dir", "--save-port", "18585"], Config, defaultConfig: false));

        Assert.Equal(18585, AgentEndpoint.SavedPort(Config));
        var cfg = new ConfigStore(Config).Get();
        Assert.Equal(18585, cfg.Port);
        Assert.Equal("fixture-phone", cfg.DeviceSerial);
        Assert.Equal(8790, cfg.Lan.Port);
        // one "port" at the top: the one written in another case is gone
        using var json = JsonDocument.Parse(File.ReadAllText(Config));
        Assert.Single(json.RootElement.EnumerateObject(), p => p.Name.Equals("port", StringComparison.OrdinalIgnoreCase));
        // and the previous file is the backup, as for a save from the settings page
        Assert.True(File.Exists(Config + ".bak"));
    }

    [Fact]
    public void SavePortWithoutSettingsWritesThem()
    {
        Assert.Null(InstallerPort.Save(Config, 18585));
        Assert.Equal(18585, AgentEndpoint.SavedPort(Config));
    }

    [Theory]
    [InlineData("""{ "lan": { "port": 18585 } }""", "Wi-Fi port")]
    [InlineData("""{ "port": 8585, """, "Could not read the settings")]
    [InlineData("[]", "Could not read the settings")]
    public void SavePortRefusesTheWifiPortAndLeavesUnreadableSettingsAlone(string json, string error)
    {
        File.WriteAllText(Config, json);
        Assert.Contains(error, InstallerPort.Save(Config, 18585));
        Assert.Equal(json, File.ReadAllText(Config));
    }

    [Theory]
    [InlineData("""{ "lan": null }""", 8766)]
    [InlineData("""{ "lan": { "enabled": true, "port": 0 } }""", 1024)]
    [InlineData("""{ "lan": { "port": 70000 } }""", 65535)]
    public void SavePortComparesTheWifiPortTheAgentWouldUse(string json, int wifi)
    {
        File.WriteAllText(Config, json);
        Assert.Contains("Wi-Fi port", InstallerPort.Save(Config, wifi));
        Assert.Equal(json, File.ReadAllText(Config));
    }

    [Theory]
    [InlineData("1023")]
    [InlineData("70000")]
    [InlineData("10080")]
    [InlineData("")]
    public void SavePortRefusesAPortOutsideTheRange(string port)
    {
        var args = port.Length == 0 ? new[] { "--print-install-dir", "--save-port" } : ["--print-install-dir", "--save-port", port];
        Assert.NotNull(InstallerPort.Run(args, Config, defaultConfig: false));
        Assert.False(File.Exists(Config));
    }

    [Fact]
    public void WithoutEitherFlagNothingHappens()
    {
        Assert.Null(InstallerPort.Run(["--print-install-dir"], Config, defaultConfig: false));
        Assert.False(File.Exists(Config));
        Assert.False(File.Exists(Output));
    }
}
