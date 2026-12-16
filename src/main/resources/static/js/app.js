// 智能个人资产配置与基金定投推荐系统 - 前端逻辑
const API_BASE = '';

// 全局状态
let currentUser = null;
let currentPage = 'login';
let selectedAssetCodes = ['000300', '000905', '000016', '399006', '518880', '511010'];
let riskAnswers = [];
let questionnaireData = null;

// ============ 工具函数 ============
function $(sel) {
    return document.querySelector(sel);
}

async function api(path, method = 'GET', body = null) {
    const opts = { method, headers: { 'Content-Type': 'application/json' } };
    if (body) {
        opts.body = JSON.stringify(body);
    }
    const resp = await fetch(API_BASE + path, opts);
    const json = await resp.json();
    if (json.code !== 200) {
        throw new Error(json.message || '请求失败');
    }
    return json.data;
}

function showPage(page) {
    document.querySelectorAll('.page').forEach(p => p.style.display = 'none');
    const el = $('#page-' + page);
    if (el) el.style.display = 'block';
    document.querySelectorAll('.nav-item').forEach(n => n.classList.remove('active'));
    const nav = document.querySelector(`.nav-item[data-page="${page}"]`);
    if (nav) nav.classList.add('active');
    currentPage = page;
}

function showSidebar(show) {
    $('#sidebar').style.display = show ? 'block' : 'none';
}

function typeName(type) {
    const map = { CASH: '现金类', STOCK: '股票类', FUND: '基金类', FIXED_INCOME: '固收类' };
    return map[type] || type;
}

// ============ 认证 ============
$('#loginBtn').addEventListener('click', async () => {
    const username = $('#loginUsername').value.trim();
    const password = $('#loginPassword').value.trim();
    if (!username || !password) {
        alert('请输入用户名和密码');
        return;
    }
    try {
        const user = await api('/api/user/login', 'POST', { username, password });
        currentUser = user;
        localStorage.setItem('userId', user.id);
        localStorage.setItem('userName', user.nickname || user.username);
        enterApp();
    } catch (e) {
        alert(e.message);
    }
});

$('#regBtn').addEventListener('click', async () => {
    const username = $('#regUsername').value.trim();
    const password = $('#regPassword').value.trim();
    const nickname = $('#regNickname').value.trim();
    if (!username || !password) {
        alert('请输入用户名和密码');
        return;
    }
    try {
        const user = await api('/api/user/register', 'POST', { username, password, nickname });
        currentUser = user;
        localStorage.setItem('userId', user.id);
        localStorage.setItem('userName', user.nickname || user.username);
        alert('注册成功！');
        enterApp();
    } catch (e) {
        alert(e.message);
    }
});

$('#toRegister').addEventListener('click', () => {
    showPage('register');
    showSidebar(false);
});

$('#toLogin').addEventListener('click', () => {
    showPage('login');
    showSidebar(false);
});

$('#logoutBtn').addEventListener('click', () => {
    currentUser = null;
    localStorage.removeItem('userId');
    localStorage.removeItem('userName');
    showPage('login');
    showSidebar(false);
    $('#logoutBtn').style.display = 'none';
    $('#userName').textContent = '未登录';
});

function enterApp() {
    $('#userName').textContent = localStorage.getItem('userName') || '用户';
    $('#logoutBtn').style.display = 'inline-block';
    showSidebar(true);
    showPage('dashboard');
    loadDashboard();
}

// ============ 导航 ============
document.querySelectorAll('.nav-item').forEach(item => {
    item.addEventListener('click', () => {
        const page = item.dataset.page;
        showPage(page);
        if (page === 'dashboard') loadDashboard();
        if (page === 'market') loadMarket();
        if (page === 'risk') loadQuestionnaire();
        if (page === 'accounts') loadAccounts();
        if (page === 'allocation') loadAssetPool();
        if (page === 'invest') { /* 无需预加载 */ }
    });
});

// ============ 资产总览 ============
async function loadDashboard() {
    if (!currentUser) return;
    try {
        const overview = await api(`/api/asset/overview?userId=${currentUser.id}`);
        renderDashboard(overview);
    } catch (e) {
        console.error(e);
    }
}

function renderDashboard(overview) {
    // 统计卡片
    const statCards = $('#statCards');
    const totalAsset = overview.totalAsset != null ? Number(overview.totalAsset) : 0;
    statCards.innerHTML = `
        <div class="stat-card">
            <div class="label">总资产（元）</div>
            <div class="value">¥${totalAsset.toLocaleString()}</div>
        </div>
        ${overview.categories.map(c => `
            <div class="stat-card">
                <div class="label">${c.typeName}</div>
                <div class="value">¥${Number(c.amount).toLocaleString()}</div>
                <div class="label" style="margin-top:4px;">占比 ${c.percent}%</div>
            </div>
        `).join('')}
    `;

    // 饼图
    const pieChart = echarts.init($('#assetPieChart'));
    pieChart.setOption({
        tooltip: { trigger: 'item', formatter: '{b}: {c}元 ({d}%)' },
        legend: { bottom: 0 },
        series: [{
            type: 'pie',
            radius: ['40%', '70%'],
            avoidLabelOverlap: true,
            itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
            label: { formatter: '{b}\n{d}%' },
            data: overview.categories.map(c => ({ name: c.typeName, value: Number(c.amount) }))
        }]
    });

    // 柱状图
    const barChart = echarts.init($('#assetBarChart'));
    barChart.setOption({
        tooltip: { trigger: 'axis' },
        grid: { left: 60, right: 20, bottom: 40, top: 20 },
        xAxis: { type: 'category', data: overview.categories.map(c => c.typeName) },
        yAxis: { type: 'value', name: '金额（元）' },
        series: [{
            type: 'bar',
            data: overview.categories.map(c => Number(c.amount)),
            itemStyle: { color: '#4299e1', borderRadius: [6, 6, 0, 0] },
            label: { show: true, position: 'top' }
        }]
    });
}

// ============ 风险测评 ============
async function loadQuestionnaire() {
    try {
        questionnaireData = await api('/api/risk/questionnaire');
        renderQuestionnaire(questionnaireData);
    } catch (e) {
        console.error(e);
    }
}

function renderQuestionnaire(data) {
    riskAnswers = new Array(data.questions.length).fill(null);
    const container = $('#questionnaire');
    container.innerHTML = data.questions.map((q, qi) => `
        <div class="question-block">
            <div class="q-title">${qi + 1}. ${q.title}</div>
            ${q.options.map((o, oi) => `
                <label class="option-item" data-q="${qi}" data-o="${oi}">
                    <input type="radio" name="q${qi}" value="${oi}">
                    ${o.label}
                </label>
            `).join('')}
        </div>
    `).join('');

    container.querySelectorAll('.option-item').forEach(item => {
        item.addEventListener('click', () => {
            const qi = parseInt(item.dataset.q);
            const oi = parseInt(item.dataset.o);
            riskAnswers[qi] = oi;
            container.querySelectorAll(`.option-item[data-q="${qi}"]`).forEach(o => o.classList.remove('selected'));
            item.classList.add('selected');
            item.querySelector('input').checked = true;
        });
    });
}

$('#submitRiskBtn').addEventListener('click', async () => {
    if (riskAnswers.some(a => a === null)) {
        alert('请完成所有题目后再提交');
        return;
    }
    if (!currentUser) return;
    try {
        const result = await api('/api/risk/assess', 'POST', {
            userId: currentUser.id,
            answers: riskAnswers,
            investmentHorizon: '3-5年',
            annualIncome: '10-30万',
            experience: '有一定经验'
        });
        renderRiskResult(result);
    } catch (e) {
        alert(e.message);
    }
});

function renderRiskResult(result) {
    const box = $('#riskResult');
    box.style.display = 'block';
    box.innerHTML = `
        <div class="result-box">
            <div class="risk-level">您的风险等级：${result.riskLevelName}（得分 ${result.riskScore}）</div>
            <p class="muted">根据您的风险偏好，建议资产配置如下：</p>
            <div class="stat-cards" style="margin-top:12px;">
                ${result.suggestedAllocation.map(s => `
                    <div class="stat-card">
                        <div class="label">${s.assetTypeName}</div>
                        <div class="value">${s.weight}%</div>
                    </div>
                `).join('')}
            </div>
        </div>
    `;
    // 同时刷新配置建议页的风险偏好
}

// ============ 资产管理 ============
async function loadAccounts() {
    if (!currentUser) return;
    try {
        const accounts = await api(`/api/asset/list?userId=${currentUser.id}`);
        renderAccounts(accounts);
    } catch (e) {
        console.error(e);
    }
}

function renderAccounts(accounts) {
    const tbody = $('#accountTable tbody');
    tbody.innerHTML = accounts.map(a => `
        <tr>
            <td>${a.accountName}</td>
            <td>${typeName(a.accountType)}</td>
            <td>${a.assetCode || '-'}</td>
            <td>${a.assetName || '-'}</td>
            <td>¥${Number(a.balance).toLocaleString()}</td>
            <td>
                <button class="btn btn-ghost" onclick="editAccount(${a.id})">编辑</button>
                <button class="btn btn-danger" onclick="deleteAccount(${a.id})">删除</button>
            </td>
        </tr>
    `).join('') || '<tr><td colspan="6" style="text-align:center;color:#999;">暂无账户，请先新增</td></tr>';
}

$('#addAccountBtn').addEventListener('click', () => {
    $('#accountModalTitle').textContent = '新增账户';
    $('#accountId').value = '';
    $('#accountName').value = '';
    $('#accountType').value = 'CASH';
    $('#accountAssetCode').value = '';
    $('#accountAssetName').value = '';
    $('#accountBalance').value = '';
    $('#accountModal').style.display = 'flex';
});

window.editAccount = async (id) => {
    const accounts = await api(`/api/asset/list?userId=${currentUser.id}`);
    const a = accounts.find(x => x.id === id);
    if (!a) return;
    $('#accountModalTitle').textContent = '编辑账户';
    $('#accountId').value = a.id;
    $('#accountName').value = a.accountName;
    $('#accountType').value = a.accountType;
    $('#accountAssetCode').value = a.assetCode || '';
    $('#accountAssetName').value = a.assetName || '';
    $('#accountBalance').value = a.balance;
    $('#accountModal').style.display = 'flex';
};

window.deleteAccount = async (id) => {
    if (!confirm('确认删除该账户？')) return;
    try {
        await api(`/api/asset/${id}`, 'DELETE');
        loadAccounts();
    } catch (e) {
        alert(e.message);
    }
};

$('#cancelAccountBtn').addEventListener('click', () => {
    $('#accountModal').style.display = 'none';
});

$('#saveAccountBtn').addEventListener('click', async () => {
    const id = $('#accountId').value;
    const body = {
        userId: currentUser.id,
        accountName: $('#accountName').value.trim(),
        accountType: $('#accountType').value,
        assetCode: $('#accountAssetCode').value.trim() || null,
        assetName: $('#accountAssetName').value.trim() || null,
        balance: parseFloat($('#accountBalance').value) || 0
    };
    if (!body.accountName) {
        alert('请输入账户名称');
        return;
    }
    try {
        if (id) {
            body.id = parseInt(id);
            await api('/api/asset/update', 'PUT', body);
        } else {
            await api('/api/asset/create', 'POST', body);
        }
        $('#accountModal').style.display = 'none';
        loadAccounts();
    } catch (e) {
        alert(e.message);
    }
});

// ============ 资产配置建议 ============
const ASSET_POOL = [
    { code: '000300', name: '沪深300指数', type: 'INDEX' },
    { code: '000905', name: '中证500指数', type: 'INDEX' },
    { code: '000016', name: '上证50指数', type: 'INDEX' },
    { code: '399006', name: '创业板指', type: 'INDEX' },
    { code: '600519', name: '贵州茅台', type: 'STOCK' },
    { code: '510300', name: '沪深300ETF', type: 'FUND' },
    { code: '510500', name: '中证500ETF', type: 'FUND' },
    { code: '512880', name: '证券ETF', type: 'FUND' },
    { code: '512800', name: '银行ETF', type: 'FUND' },
    { code: '518880', name: '黄金ETF', type: 'FUND' },
    { code: '513100', name: '纳指ETF', type: 'FUND' },
    { code: '511010', name: '国债ETF', type: 'BOND' },
    { code: '511990', name: '华宝添益(货币ETF)', type: 'FUND' },
];

function loadAssetPool() {
    const pool = $('#assetPool');
    pool.innerHTML = ASSET_POOL.map(a => `
        <div class="asset-chip ${selectedAssetCodes.includes(a.code) ? 'selected' : ''}" data-code="${a.code}">
            ${a.name} (${a.code})
        </div>
    `).join('');
    pool.querySelectorAll('.asset-chip').forEach(chip => {
        chip.addEventListener('click', () => {
            const code = chip.dataset.code;
            if (selectedAssetCodes.includes(code)) {
                selectedAssetCodes = selectedAssetCodes.filter(c => c !== code);
                chip.classList.remove('selected');
            } else {
                if (selectedAssetCodes.length >= 8) {
                    alert('最多选择8个资产');
                    return;
                }
                selectedAssetCodes.push(code);
                chip.classList.add('selected');
            }
        });
    });
}

$('#calcAllocationBtn').addEventListener('click', async () => {
    if (selectedAssetCodes.length < 2) {
        alert('请至少选择2个资产');
        return;
    }
    // 读取用户最近一次风险测评得分，未测评则默认平衡型（50分）
    let riskScore = 50;
    try {
        const profile = await api(`/api/risk/latest?userId=${currentUser.id}`);
        if (profile && profile.riskScore != null) {
            riskScore = profile.riskScore;
        }
    } catch (e) {
        // 无画像，使用默认值
    }
    try {
        const result = await api(`/api/allocation/advice/risk?riskScore=${riskScore}`, 'POST', {
            userId: currentUser.id,
            assetCodes: selectedAssetCodes
        });
        renderAllocation(result);
    } catch (e) {
        alert(e.message);
    }
});

function renderAllocation(alloc) {
    const box = $('#allocationResult');
    box.style.display = 'block';

    // 统计卡片
    $('#allocStatCards').innerHTML = `
        <div class="stat-card">
            <div class="label">风险等级</div>
            <div class="value">${alloc.riskLevelName}</div>
        </div>
        <div class="stat-card">
            <div class="label">预期年化收益</div>
            <div class="value positive">${(Number(alloc.expectedReturn) * 100).toFixed(2)}%</div>
        </div>
        <div class="stat-card">
            <div class="label">预期波动率</div>
            <div class="value">${(Number(alloc.volatility) * 100).toFixed(2)}%</div>
        </div>
        <div class="stat-card">
            <div class="label">夏普比率</div>
            <div class="value">${Number(alloc.sharpeRatio).toFixed(3)}</div>
        </div>
    `;

    // 权重饼图
    const pie = echarts.init($('#allocPieChart'));
    pie.setOption({
        tooltip: { trigger: 'item', formatter: '{b}: {d}%' },
        legend: { bottom: 0 },
        series: [{
            type: 'pie',
            radius: ['35%', '65%'],
            itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
            label: { formatter: '{b}\n{d}%' },
            data: alloc.weights.map(w => ({
                name: w.assetName,
                value: Number(w.weight)
            }))
        }]
    });

    // 有效前沿散点图
    const frontier = echarts.init($('#frontierChart'));
    const points = alloc.efficientFrontier.map(p => [Number(p.volatility) * 100, Number(p.expectedReturn) * 100]);
    frontier.setOption({
        tooltip: { trigger: 'item', formatter: p => `波动率: ${p.value[0].toFixed(2)}%<br/>收益: ${p.value[1].toFixed(2)}%` },
        xAxis: { type: 'value', name: '波动率（%）', nameLocation: 'middle', nameGap: 25 },
        yAxis: { type: 'value', name: '预期收益（%）', nameLocation: 'middle', nameGap: 35 },
        series: [{
            type: 'scatter',
            data: points,
            symbolSize: 6,
            itemStyle: { color: '#4299e1' },
            markPoint: {
                data: [{
                    coord: [Number(alloc.volatility) * 100, Number(alloc.expectedReturn) * 100],
                    name: '最优组合',
                    symbolSize: 16,
                    itemStyle: { color: '#e53e3e' }
                }]
            }
        }]
    });
}

// ============ 智能定投 ============
$('#runBacktestBtn').addEventListener('click', async () => {
    const assetCode = $('#investAsset').value;
    const amount = parseFloat($('#investAmount').value);
    const startDate = $('#investStart').value;
    const endDate = $('#investEnd').value;
    if (!amount || amount <= 0) {
        alert('请输入有效的定投金额');
        return;
    }
    if (!startDate || !endDate) {
        alert('请选择回测日期');
        return;
    }
    try {
        const result = await api('/api/invest/backtest', 'POST', {
            userId: currentUser.id,
            assetCode,
            amount,
            frequency: 'MONTHLY',
            startDate,
            endDate
        });
        renderBacktest(result);
    } catch (e) {
        alert(e.message);
    }
});

function renderBacktest(result) {
    const box = $('#backtestResult');
    box.style.display = 'block';

    const regular = result.regular;
    const smart = result.smart;

    $('#backtestCards').innerHTML = `
        <div class="compare-card">
            <div class="strategy-name">普通定投</div>
            <div class="row"><span>总投入</span><span class="val">¥${Number(regular.totalInvested).toLocaleString()}</span></div>
            <div class="row"><span>期末市值</span><span class="val">¥${Number(regular.finalValue).toLocaleString()}</span></div>
            <div class="row"><span>总收益</span><span class="val positive">¥${Number(regular.totalProfit).toLocaleString()}</span></div>
            <div class="row"><span>收益率</span><span class="val positive">${regular.returnRate}%</span></div>
        </div>
        <div class="compare-card">
            <div class="strategy-name">均线偏离度智能定投</div>
            <div class="row"><span>总投入</span><span class="val">¥${Number(smart.totalInvested).toLocaleString()}</span></div>
            <div class="row"><span>期末市值</span><span class="val">¥${Number(smart.finalValue).toLocaleString()}</span></div>
            <div class="row"><span>总收益</span><span class="val positive">¥${Number(smart.totalProfit).toLocaleString()}</span></div>
            <div class="row"><span>收益率</span><span class="val positive">${smart.returnRate}%</span></div>
        </div>
    `;

    // 走势对比图
    const chart = echarts.init($('#backtestChart'));
    const dates = result.timeSeries.map(t => t.date);
    chart.setOption({
        tooltip: { trigger: 'axis' },
        legend: { data: ['普通定投', '智能定投'] },
        grid: { left: 80, right: 20, bottom: 40, top: 40 },
        xAxis: { type: 'category', data: dates, boundaryGap: false },
        yAxis: { type: 'value', name: '资产价值（元）' },
        dataZoom: [{ type: 'inside' }, { type: 'slider' }],
        series: [
            {
                name: '普通定投',
                type: 'line',
                data: result.timeSeries.map(t => Number(t.regularValue)),
                smooth: true,
                showSymbol: false,
                lineStyle: { width: 2 }
            },
            {
                name: '智能定投',
                type: 'line',
                data: result.timeSeries.map(t => Number(t.smartValue)),
                smooth: true,
                showSymbol: false,
                lineStyle: { width: 2 }
            }
        ]
    });
}

// ============ 行情看板 ============
let klineChartInstance = null;
let marketAssets = [];

async function loadMarket() {
    try {
        // 加载资产列表
        const assets = await api('/api/market/assets');
        marketAssets = assets;
        const select = $('#klineAsset');
        if (select.options.length === 0) {
            select.innerHTML = assets.map(a => `<option value="${a.code}">${a.name} (${a.code})</option>`).join('');
        }
        loadKline();
    } catch (e) {
        console.error(e);
    }
}

async function loadKline() {
    const assetCode = $('#klineAsset').value;
    const limit = $('#klineLimit').value;
    try {
        const data = await api(`/api/market/kline?assetCode=${assetCode}&limit=${limit}`);
        renderKline(data);
    } catch (e) {
        console.error(e);
    }
}

function renderKline(data) {
    $('#klineTitle').textContent = `${data.assetName} (${data.assetCode}) K线走势`;

    // ECharts K线数据格式：[开盘, 收盘, 最低, 最高]
    const klineData = data.klines.map(k => [k.open, k.close, k.low, k.high]);
    const dates = data.klines.map(k => k.date);
    const volumes = data.klines.map((k, i) => ({
        value: k.volume,
        itemStyle: { color: k.close >= k.open ? '#e53e3e' : '#38a169' }
    }));

    if (!klineChartInstance) {
        klineChartInstance = echarts.init($('#klineChart'));
    }
    klineChartInstance.setOption({
        tooltip: {
            trigger: 'axis',
            axisPointer: { type: 'cross' },
            formatter: params => {
                const k = params[0];
                if (!k) return '';
                const idx = k.dataIndex;
                const d = data.klines[idx];
                return `${d.date}<br/>开: ${d.open}  收: ${d.close}<br/>高: ${d.high}  低: ${d.low}<br/>量: ${d.volume}`;
            }
        },
        axisPointer: { link: [{ xAxisIndex: 'all' }] },
        grid: [
            { left: 70, right: 20, top: 20, height: '60%' },
            { left: 70, right: 20, top: '72%', height: '18%' }
        ],
        xAxis: [
            { type: 'category', data: dates, boundaryGap: true, axisLine: { onZero: false } },
            { type: 'category', gridIndex: 1, data: dates, boundaryGap: true, axisLabel: { show: false } }
        ],
        yAxis: [
            { scale: true, splitArea: { show: true } },
            { gridIndex: 1, splitNumber: 2, axisLabel: { show: false }, axisLine: { show: false }, axisTick: { show: false } }
        ],
        dataZoom: [
            { type: 'inside', xAxisIndex: [0, 1], start: 0, end: 100 },
            { show: true, xAxisIndex: [0, 1], type: 'slider', bottom: 0, start: 0, end: 100 }
        ],
        series: [
            {
                type: 'candlestick',
                data: klineData,
                itemStyle: {
                    color: '#e53e3e',        // 涨（阳线）红
                    color0: '#38a169',       // 跌（阴线）绿
                    borderColor: '#e53e3e',
                    borderColor0: '#38a169'
                }
            },
            {
                name: '成交量',
                type: 'bar',
                xAxisIndex: 1,
                yAxisIndex: 1,
                data: volumes
            }
        ]
    });
}

$('#refreshKlineBtn').addEventListener('click', loadKline);
$('#klineAsset').addEventListener('change', loadKline);
$('#klineLimit').addEventListener('change', loadKline);

// ============ 初始化 ============
window.addEventListener('resize', () => {
    const charts = ['assetPieChart', 'assetBarChart', 'allocPieChart', 'frontierChart', 'backtestChart', 'klineChart'];
    charts.forEach(id => {
        const el = document.getElementById(id);
        if (el) {
            const instance = echarts.getInstanceByDom(el);
            if (instance) instance.resize();
        }
    });
});

// 检查是否已登录
(function init() {
    const userId = localStorage.getItem('userId');
    if (userId) {
        // 尝试恢复用户信息
        currentUser = { id: parseInt(userId), nickname: localStorage.getItem('userName') };
        enterApp();
    } else {
        showPage('login');
        showSidebar(false);
    }
})();
