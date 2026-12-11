import mc from "minecraftstatuspinger";
import cron from "node-cron"

const ADDRESS = "alpha.hypixel.net";
let lastMaxPlayers = -1

async function main() {
    console.log(new Date().toISOString().replace('T', ' ').substring(0, 19), "Starting...");
    const webhookUrl = process.env.WEBHOOK_URL;
    const roleId = process.env.ROLE_ID;

    if (!webhookUrl || !roleId) {
        throw new Error("Env variables missing");
    }
    cron.schedule('*/15 * * * * *', async () => {
        await checkServer(webhookUrl, roleId);
    });
}

async function checkServer(webhookUrl: string, roleId: string) {
    const status = await mc.lookup({
        host: ADDRESS,
        timeout: 5000
    });

    if (!status.status || !status.status.players) return;


    const maxPlayers = status.status.players.max
    if (isNaN(maxPlayers) || maxPlayers < 0) {
        return;
    }

    if (lastMaxPlayers == -1) {
        lastMaxPlayers = maxPlayers;
        return;
    }

    if (maxPlayers == lastMaxPlayers) return;

    const res = await fetch(new URL(webhookUrl), {
        method: 'POST',
        headers: {
            "Content-Type": "application/json; charset=UTF-8"
        },
        body: getEmbedString(maxPlayers, roleId)
    });

    if (res.status === 200) {
    }

    if (res.status < 200 || res.status >= 300) {
        console.error(`Discord webhook failed with HTTP ${res.status}: ${res.body}`);
        return;
    }

    lastMaxPlayers = maxPlayers;
}

function getEmbedString(maxPlayers: number, roleId: string): string {
    const contentString = maxPlayers >= 100
        ? `"content": "<@&${roleId}>",`
        : "";

    return `{${contentString}"embeds": [{"title": "Alpha Member Change","description": "Max Players is now ${maxPlayers}","color": 16777215}]}`
}

void main()
