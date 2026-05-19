// ============================================================
// JT/T 808 演示前端逻辑
// ============================================================

(function () {
  'use strict';

  // -------- 导航切换 --------
  const navItems = document.querySelectorAll('.nav-item');
  const pages = document.querySelectorAll('.page');

  navItems.forEach(item => {
    item.addEventListener('click', e => {
      e.preventDefault();
      const target = item.dataset.tab;
      navItems.forEach(n => n.classList.toggle('active', n === item));
      pages.forEach(p => p.classList.toggle('active', p.id === 'page-' + target));
    });
  });

  // -------- 通用工具 --------
  function el(tag, opts = {}) {
    const e = document.createElement(tag);
    if (opts.cls) e.className = opts.cls;
    if (opts.text != null) e.textContent = opts.text;
    if (opts.html != null) e.innerHTML = opts.html;
    Object.entries(opts.attrs || {}).forEach(([k, v]) => e.setAttribute(k, v));
    return e;
  }

  function setStatus(node, text, kind) {
    node.textContent = text || '';
    node.className = 'parse-status' + (kind ? ' ' + kind : '');
  }

  /**
   * 把字段列表与 hex 字节流渲染成可交互的小方块组
   * 返回创建的 byte-cell DOM 列表，便于后续高亮
   */
  function renderHexGrid(container, unescapedHex, fields) {
    container.innerHTML = '';
    const totalBytes = unescapedHex.length / 2;
    const cells = [];

    // 给每个字节标记 category（按 fields 的字节范围）
    const catArr = new Array(totalBytes).fill('body');
    fields.forEach(f => {
      for (let i = 0; i < f.length; i++) {
        if (f.start + i < totalBytes) catArr[f.start + i] = f.category;
      }
    });

    for (let i = 0; i < totalBytes; i++) {
      const byte = unescapedHex.substr(i * 2, 2);
      const cell = el('div', {
        cls: 'byte-cell cat-' + catArr[i],
      });
      cell.appendChild(el('span', { cls: 'byte-val', text: byte }));
      cell.appendChild(el('span', { cls: 'byte-index', text: String(i) }));
      container.appendChild(cell);
      cells.push(cell);
    }
    return cells;
  }

  function renderFieldTable(tbody, fields, cells) {
    tbody.innerHTML = '';
    fields.forEach(f => {
      const tr = el('tr', { cls: 'cat-' + f.category });
      tr.appendChild(el('td', { cls: 'field-name', text: f.name }));
      tr.appendChild(el('td', { cls: 'field-range', text: `${f.start} ~ ${f.start + f.length - 1}` }));
      tr.appendChild(el('td', { cls: 'field-hex', text: f.rawHex }));
      tr.appendChild(el('td', { cls: 'field-value', text: f.value }));
      tr.appendChild(el('td', { cls: 'field-desc', text: f.description }));

      tr.addEventListener('mouseenter', () => {
        for (let i = f.start; i < f.start + f.length; i++) {
          if (cells[i]) cells[i].classList.add('highlight');
        }
      });
      tr.addEventListener('mouseleave', () => {
        cells.forEach(c => c.classList.remove('highlight'));
      });
      tbody.appendChild(tr);
    });
  }

  function renderSummary(container, summary) {
    container.innerHTML = '';
    if (!summary) return;
    Object.entries(summary).forEach(([k, v]) => {
      const card = el('div', { cls: 'summary-card' });
      card.appendChild(el('div', { cls: 'summary-label', text: k }));
      const valueClass =
        k === '报警状态'
          ? (String(v).includes('无报警') ? 'summary-value ok' : 'summary-value danger')
          : 'summary-value';
      card.appendChild(el('div', { cls: valueClass, text: String(v) }));
      container.appendChild(card);
    });
  }

  // ============================================================
  // 加载示例报文
  // ============================================================
  const sampleSelect = document.getElementById('sample-select');
  const hexInput = document.getElementById('hex-input');

  fetch('/api/jtt808/samples')
    .then(r => r.json())
    .then(data => {
      Object.entries(data).forEach(([key, sample]) => {
        const opt = el('option', { text: sample.label, attrs: { value: sample.hex } });
        sampleSelect.appendChild(opt);
      });
      // 默认填一个
      const firstKey = Object.keys(data)[0];
      if (firstKey) hexInput.value = data[firstKey].hex;
    });

  sampleSelect.addEventListener('change', e => {
    if (e.target.value) hexInput.value = e.target.value;
  });

  // ============================================================
  // 解析按钮
  // ============================================================
  const btnParse = document.getElementById('btn-parse');
  const btnClear = document.getElementById('btn-clear');
  const parseStatus = document.getElementById('parse-status');
  const parseResult = document.getElementById('parse-result');
  const hexGrid = document.getElementById('hex-grid');
  const fieldTbody = document.querySelector('#field-table tbody');
  const summaryGrid = document.getElementById('summary-grid');

  btnClear.addEventListener('click', () => {
    hexInput.value = '';
    parseResult.classList.add('hidden');
    setStatus(parseStatus, '');
  });

  btnParse.addEventListener('click', async () => {
    const hex = hexInput.value.trim();
    if (!hex) {
      setStatus(parseStatus, '请输入 hex 报文', 'error');
      return;
    }
    setStatus(parseStatus, '解析中…');
    try {
      const res = await fetch('/api/jtt808/parse', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ hex }),
      });
      const data = await res.json();
      if (!data.success) {
        setStatus(parseStatus, '❌ ' + data.message, 'error');
        parseResult.classList.add('hidden');
        return;
      }
      setStatus(parseStatus, '✓ 解析成功', 'success');
      parseResult.classList.remove('hidden');

      const cells = renderHexGrid(hexGrid, data.unescapedHex, data.fields);
      renderFieldTable(fieldTbody, data.fields, cells);
      renderSummary(summaryGrid, data.summary);
    } catch (e) {
      setStatus(parseStatus, '❌ 请求失败：' + e.message, 'error');
    }
  });

  // ============================================================
  // 构造指令按钮
  // ============================================================
  const btnBuild = document.getElementById('btn-build');
  const buildStatus = document.getElementById('build-status');
  const cmdResult = document.getElementById('command-result');
  const hexOutput = document.getElementById('hex-output');
  const cmdHexGrid = document.getElementById('cmd-hex-grid');
  const cmdFieldTbody = document.querySelector('#cmd-field-table tbody');
  const btnCopy = document.getElementById('btn-copy');
  const deviceIdInput = document.getElementById('device-id');

  btnBuild.addEventListener('click', async () => {
    const deviceId = deviceIdInput.value.trim();
    if (!deviceId) {
      setStatus(buildStatus, '请输入终端手机号', 'error');
      return;
    }
    setStatus(buildStatus, '生成中…');
    try {
      const res = await fetch('/api/jtt808/command/query-position', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ deviceId }),
      });
      const data = await res.json();
      if (!data.success) {
        setStatus(buildStatus, '❌ ' + data.message, 'error');
        cmdResult.classList.add('hidden');
        return;
      }
      setStatus(buildStatus, '✓ 生成成功', 'success');
      cmdResult.classList.remove('hidden');
      hexOutput.textContent = formatHex(data.hex);
      const cells = renderHexGrid(cmdHexGrid, data.hex, data.fields);
      renderFieldTable(cmdFieldTbody, data.fields, cells);

      // 通俗解读区域：同步显示当前输入的手机号
      const phoneSpan = document.getElementById('speech-phone');
      if (phoneSpan) phoneSpan.textContent = padDeviceId(deviceId);
    } catch (e) {
      setStatus(buildStatus, '❌ 请求失败：' + e.message, 'error');
    }
  });

  btnCopy.addEventListener('click', () => {
    const text = hexOutput.textContent.replace(/\s+/g, '');
    navigator.clipboard.writeText(text).then(() => {
      btnCopy.textContent = '已复制 ✓';
      setTimeout(() => (btnCopy.textContent = '复制'), 1500);
    });
  });

  function formatHex(hex) {
    return hex.match(/.{1,2}/g).join(' ');
  }

  function padDeviceId(id) {
    if (!id) return '';
    if (id.length >= 12) return id.slice(-12);
    return id.padStart(12, '0');
  }

  // 跨 Tab 跳转链接（演示说明页里的"切到下行指令"）
  document.querySelectorAll('[data-jump-tab]').forEach(a => {
    a.addEventListener('click', e => {
      e.preventDefault();
      const target = a.dataset.jumpTab;
      navItems.forEach(n => n.classList.toggle('active', n.dataset.tab === target));
      pages.forEach(p => p.classList.toggle('active', p.id === 'page-' + target));
      window.scrollTo({ top: 0, behavior: 'smooth' });
    });
  });
})();
