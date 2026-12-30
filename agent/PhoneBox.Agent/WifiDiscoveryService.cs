using System.Net;
using System.Net.Sockets;
using System.Security.Cryptography.X509Certificates;
using System.Text;
using System.Text.Json;

namespace PhoneBox.Agent;

/// <summary>
/// Lightweight UDP broadcast responder (port 53535) so Android phones on the same Wi-Fi network
/// automatically discover this PC and pair with 1 tap without typing IPs or scanning QR.
/// </summary>
public sealed class WifiDiscoveryService(ConfigStore cfg, PairingCodes codes, Func<X509Certificate2?> getCert, Func<int> getLanPort) : BackgroundService
{
    public const int UdpPort = 53535;
    private const string Magic = "MONITORBOX_DISCOVER";

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        UdpClient? udp = null;
        try
        {
            udp = new UdpClient();
            udp.Client.SetSocketOption(SocketOptionLevel.Socket, SocketOptionName.ReuseAddress, true);
            udp.Client.Bind(new IPEndPoint(IPAddress.Any, UdpPort));
        }
        catch
        {
            udp?.Dispose();
            return;
        }

        using (udp)
        {
            while (!stoppingToken.IsCancellationRequested)
            {
                try
                {
                    var res = await udp.ReceiveAsync(stoppingToken);
                    var msg = Encoding.UTF8.GetString(res.Buffer).Trim();
                    if (!msg.StartsWith(Magic, StringComparison.Ordinal)) continue;

                    var lan = cfg.Get().Lan;
                    var cert = getCert();
                    var lanPort = getLanPort();
                    if (!lan.Enabled || cert is null || lanPort <= 0) continue;

                    var hosts = Lan.Addresses(lan.ExtraHosts);
                    var fp = Lan.Fingerprint(cert);
                    var (code, _, _) = codes.Start(DateTimeOffset.UtcNow.ToUnixTimeMilliseconds());
                    var link = PairingCodes.Link(Environment.MachineName, fp, lanPort, hosts, code);

                    var payload = JsonSerializer.SerializeToUtf8Bytes(new
                    {
                        app = "MonitorBox Lite",
                        pc = Environment.MachineName,
                        version = AppPaths.Version,
                        port = lanPort,
                        hosts,
                        fingerprint = fp,
                        check = PairingCodes.Check(fp),
                        link,
                    });
                    await udp.SendAsync(payload, res.RemoteEndPoint, stoppingToken);
                }
                catch (OperationCanceledException)
                {
                    break;
                }
                catch
                {
                    // Ignore transient socket errors and keep listening
                }
            }
        }
    }
}
