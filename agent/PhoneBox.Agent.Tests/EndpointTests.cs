using PhoneBox.Agent;
using Xunit;

public sealed class EndpointTests
{
    [Fact]
    public void DefaultsAndIsolatedInstancesHaveDistinctUrlsAndMutexes()
    {
        var standard = AgentEndpoint.FromArgs([]);
        var isolated = AgentEndpoint.FromArgs(["--config", "test.json", "--port", "18585"]);
        Assert.Equal(8585, standard.Port);
        Assert.Equal(@"Local\PhoneBox.Agent", standard.MutexName);
        Assert.Equal("http://127.0.0.1:18585/", isolated.SettingsUrl);
        Assert.NotEqual(standard.MutexName, isolated.MutexName);
    }

    [Theory]
    [InlineData("0")]
    [InlineData("65536")]
    [InlineData("not-a-port")]
    [InlineData("8585; command")]
    [InlineData("6000")]
    [InlineData("10080")]
    public void InvalidPortsAreRejected(string value) => Assert.Throws<ArgumentException>(() => AgentEndpoint.FromArgs(["--port", value]));

    [Theory]
    [InlineData(1024, true)]
    [InlineData(65535, true)]
    [InlineData(18585, true)]
    [InlineData(1023, false)]
    [InlineData(65536, false)]
    // browsers refuse these (the Fetch Standard's bad ports): the settings page could not open there
    [InlineData(1719, false)]
    [InlineData(2049, false)]
    [InlineData(5060, false)]
    [InlineData(6000, false)]
    [InlineData(6667, false)]
    [InlineData(10080, false)]
    public void ValidPortsAreInRangeAndOpenInABrowser(int port, bool expected) => Assert.Equal(expected, AgentEndpoint.Valid(port));

    [Fact]
    public void ADevelopmentAgentOnTheDefaultPortHasALockOfItsOwn()
    {
        // the installed agent may run on another port: --port 8585 must not stop at its lock and open a page that is not there
        var development = AgentEndpoint.FromArgs(["--port", "8585"]);
        Assert.Equal(@"Local\PhoneBox.Agent.8585", development.MutexName);
        Assert.NotEqual(AgentEndpoint.FromArgs([], () => 18585).MutexName, development.MutexName);
    }

    private static string? SaveError(string json, int[]? ours = null, string? problem = null, string? program = null) =>
        AgentEndpoint.SaveError(json, ours ?? [8585], _ => problem, _ => program);

    [Theory]
    [InlineData("""{ "port": "18585" }""")]
    [InlineData("""{ "port": null }""")]
    [InlineData("""{ "port": 18585.5 }""")]
    [InlineData("""{ "port": 80 }""")]
    [InlineData("""{ "port": 6000 }""")]
    [InlineData("""{ "port": 18585, "Port": "x" }""")]
    public void ASaveWithABadPortIsRefused(string json) => Assert.StartsWith("The local port must be between 1024 and 65535", SaveError(json));

    [Theory]
    [InlineData("""{ "port": 18585 }""")]
    [InlineData("""{ "deviceSerial": null }""")]
    [InlineData("not json")]
    public void ASaveWithAFreePortOrNoneIsAccepted(string json) => Assert.Null(SaveError(json));

    [Fact]
    public void ASaveWithATakenPortNamesWhatHoldsIt()
    {
        Assert.Equal("Port 18585 is used by Code (PID 23788): choose another local port",
            SaveError("""{ "port": 18585 }""", problem: "in-use", program: "Code (PID 23788)"));
        Assert.Equal("Port 18585 is used by another program: choose another local port",
            SaveError("""{ "port": 18585 }""", problem: "in-use"));
        Assert.Equal("Port 18585 is reserved by the system: choose another local port",
            SaveError("""{ "port": 18585 }""", problem: "reserved"));
        Assert.Equal("Port 18585 is used by Code (PID 23788): choose another local port",
            SaveError("""{ "port": 18585 }""", problem: "reserved", program: "Code (PID 23788)"));
        Assert.Null(SaveError("""{ "port": 18585 }""", problem: "failed"));
    }

    [Fact]
    public void ThePortsOfTheAgentItselfAreNotChecked()
    {
        // the agent holds the port it runs on, and its Wi-Fi and USB ones; one already saved was checked when it was saved
        Assert.Null(SaveError("""{ "port": 8585 }""", problem: "in-use"));
        Assert.Null(SaveError("""{ "port": 18585 }""", ours: [8585, 18585], problem: "in-use"));
        Assert.Null(SaveError("""{ "port": 8766 }""", ours: [8585, 8585, 41234, 8766], problem: "in-use", program: "PhoneBox.Agent (PID 4242)"));
        Assert.Equal("Port 18585 is used by Code (PID 23788): choose another local port",
            SaveError("""{ "port": 18585 }""", ours: [8585, 8585, 41234, 8766], problem: "in-use", program: "Code (PID 23788)"));
    }

    [Fact]
    public void MissingAndRepeatedPortsAreRejected()
    {
        Assert.Throws<ArgumentException>(() => AgentEndpoint.FromArgs(["--port"]));
        Assert.Throws<ArgumentException>(() => AgentEndpoint.FromArgs(["--port", "18585", "--port", "18766"]));
    }

    [Fact]
    public void TheInstalledAgentUsesTheSavedPortAndKeepsItsLock()
    {
        var saved = AgentEndpoint.FromArgs(["--config", "test.json"], () => 18585);
        Assert.Equal(18585, saved.Port);
        Assert.False(saved.FromArgument);
        Assert.Equal("http://127.0.0.1:18585/", saved.SettingsUrl);
        // the lock is the installed agent's whatever its port: a second launch after a port change must find it
        Assert.Equal(@"Local\PhoneBox.Agent", saved.MutexName);
    }

    [Fact]
    public void PortArgumentWinsAndTheSavedPortIsNotRead()
    {
        var development = AgentEndpoint.FromArgs(["--port", "18766"], () => throw new InvalidOperationException("read"));
        Assert.Equal(18766, development.Port);
        Assert.True(development.FromArgument);
        Assert.Equal(@"Local\PhoneBox.Agent.18766", development.MutexName);
        // beside an installed agent that saved 18766, the development agent still has a lock of its own
        Assert.NotEqual(AgentEndpoint.FromArgs([], () => 18766).MutexName, development.MutexName);
    }

    [Theory]
    [InlineData("""{ "port": 18585 }""", 18585)]
    [InlineData("""{ "Port": 18585 }""", 18585)]
    [InlineData("""{ "port": 18585, "port": 18766 }""", 18766)]
    [InlineData("""{ "port": 18585, "port": "x" }""", 8585)]
    [InlineData("""{ "deviceSerial": null }""", 8585)]
    [InlineData("""{ "port": 1023 }""", 8585)]
    [InlineData("""{ "port": 65536 }""", 8585)]
    [InlineData("""{ "port": "18585" }""", 8585)]
    [InlineData("""{ "port": 18585.5 }""", 8585)]
    [InlineData("""{ "port": null }""", 8585)]
    [InlineData("[18585]", 8585)]
    [InlineData("not json", 8585)]
    [InlineData("""
        {
          // comments and a trailing comma, as in config.default.json
          "port": 18585,
        }
        """, 18585)]
    public void SavedPortIsReadLikeTheSettings(string json, int expected)
    {
        var path = Path.Combine(Path.GetTempPath(), $"phonebox-port-{Guid.NewGuid():N}.json");
        File.WriteAllText(path, json);
        try { Assert.Equal(expected, AgentEndpoint.SavedPort(path)); }
        finally { File.Delete(path); }
    }

    [Fact]
    public void SavedPortWithoutASettingsFileIsTheDefault() =>
        Assert.Equal(8585, AgentEndpoint.SavedPort(Path.Combine(Path.GetTempPath(), $"phonebox-missing-{Guid.NewGuid():N}", "config.json")));

    [Theory]
    [InlineData("""{ "port": 18585 }""", 18585)]
    [InlineData("""{ "port": 80 }""", 8585)]
    [InlineData("""{ "port": 70000 }""", 8585)]
    [InlineData("""{ "port": 6000 }""", 8585)]
    [InlineData("""{ "port": "x" }""", 8585)]
    [InlineData("""{ "port": "18585" }""", 8585)]
    [InlineData("""{ "port": null }""", 8585)]
    [InlineData("""{ "port": 18585.5 }""", 8585)]
    [InlineData("""{ "port": [18585] }""", 8585)]
    [InlineData("{}", 8585)]
    public void ConfigStoreNormalizesThePortAsSavedPortReadsIt(string json, int expected)
    {
        var path = Path.Combine(Path.GetTempPath(), $"phonebox-port-{Guid.NewGuid():N}.json");
        File.WriteAllText(path, json);
        try
        {
            Assert.Equal(expected, new ConfigStore(path).Get().Port);
            Assert.Equal(expected, AgentEndpoint.SavedPort(path));
        }
        finally { File.Delete(path); }
    }

    [Theory]
    [InlineData("\"x\"")]
    [InlineData("null")]
    [InlineData("{ \"n\": 1 }")]
    public void ABadPortDoesNotCostTheRestOfTheSettings(string port)
    {
        var path = Path.Combine(Path.GetTempPath(), $"phonebox-port-{Guid.NewGuid():N}.json");
        File.WriteAllText(path, $$"""{ "port": {{port}}, "adbPath": "/opt/adb", "libreHardwareMonitorPort": 8086 }""");
        try
        {
            var c = new ConfigStore(path).Get();
            Assert.Equal(8585, c.Port);
            Assert.Equal("/opt/adb", c.AdbPath);
            Assert.Equal(8086, c.LibreHardwareMonitorPort);
        }
        finally { File.Delete(path); }
    }

    [Fact]
    public void ThePhoneDoesNotGetTheLocalPort()
    {
        var phone = System.Text.Json.JsonSerializer.SerializeToElement(new AgentConfig { Port = 18585 }.ToPublic(), ConfigStore.WriteOpts);
        Assert.False(phone.TryGetProperty("port", out _));
    }

    [Fact]
    public void RestartPreservesTheConfigPathAndPortAsSeparateArguments()
    {
        var info = AppRestart.StartInfo("PhoneBoxAgent.exe", ["--config", "C:/test folder/config.json", "--port", "18585", "--restart"]);
        Assert.Equal(new[] { "--config", "C:/test folder/config.json", "--port", "18585", "--restart" }, info.ArgumentList);
        Assert.False(info.UseShellExecute);
        var hosted = AppRestart.StartInfo("dotnet", ["--port", "18585"]);
        Assert.EndsWith("PhoneBoxAgent.dll", hosted.ArgumentList[0]);
    }

    [Theory]
    // the saved port applies at the restart, and so does the Wi-Fi port: a save may hand the old local port to Wi-Fi
    [InlineData("""{"port":18585,"lan":{"enabled":true,"port":8585}}""", 18585)]
    [InlineData("""{"lan":{"enabled":true}}""", 8585)]
    [InlineData("""{"port":18585,"PORT":19765}""", 19765)]
    // a bad port is refused by SaveError first; here it leaves the running one
    [InlineData("""{"port":"x"}""", 9000)]
    [InlineData("not json", 9000)]
    public void ThePortAfterTheRestartIsTheSavedOne(string json, int expected) =>
        Assert.Equal(expected, new AgentEndpoint(9000).PortAfterRestart(json));

    [Fact]
    public void AnAgentStartedWithPortKeepsItAfterTheRestart() =>
        Assert.Equal(18585, AgentEndpoint.FromArgs(["--port", "18585"]).PortAfterRestart("""{"port":19765}"""));

    [Fact]
    public void AWifiPortEqualToTheOldLocalPortIsAcceptedWhenTheSaveMovesTheLocalPort()
    {
        const string json = """{"port":18585,"lan":{"enabled":true,"port":8766}}""";
        Assert.False(Program.LanPortCollidesWithLocal(json, new AgentEndpoint(8766).PortAfterRestart(json)));
        Assert.True(Program.LanPortCollidesWithLocal(json, AgentEndpoint.FromArgs(["--port", "8766"]).PortAfterRestart(json)));
    }
}
